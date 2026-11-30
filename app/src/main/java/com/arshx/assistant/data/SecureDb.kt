package com.arshx.assistant.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.io.File
import java.io.RandomAccessFile
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Holds the database passphrase. A random 32-byte secret is created once, locked with an
 * AES key that lives inside the Android Keystore (hardware-backed on most phones, never leaves it),
 * and only the locked copy is stored on disk.
 */
object KeyVault {
    private const val ALIAS = "arshx_db_key_v1"
    private const val PREFS = "arshx_vault"
    private const val ENTRY = "db_secret"

    /** Thrown when an encrypted database exists but its key cannot be recovered. ArshX never replaces the key silently. */
    class KeyLostException : IllegalStateException("The key for the encrypted database is not available on this phone.")

    @Synchronized
    fun passphrase(ctx: Context): ByteArray {
        val prefs = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val stored = prefs.getString(ENTRY, null)
        val dbExists = ctx.getDatabasePath(SecureDb.ENC_NAME).exists()
        if (stored != null) {
            try { return unwrap(stored) } catch (_: Exception) { /* fall through */ }
            if (dbExists) throw KeyLostException()          // never make a new key while a database depends on the old one
        } else if (dbExists) {
            throw KeyLostException()                        // database without a key: do not invent a new key
        }
        val secret = ByteArray(32).also { SecureRandom().nextBytes(it) }
        // commit() writes now and tells us if it worked; apply() could lose the key if the app is killed right after
        if (!prefs.edit().putString(ENTRY, wrap(secret)).commit()) throw IllegalStateException("Could not save the database key.")
        return secret
    }

    /** Recovery when the key is gone: the unreadable database is kept (renamed), not deleted, and a clean start is made. */
    fun moveAsideUnreadable(ctx: Context): Boolean {
        val app = ctx.applicationContext
        val stamp = System.currentTimeMillis()
        var ok = true
        for (suffix in listOf("", "-wal", "-shm", "-journal")) {
            val f = File(app.getDatabasePath(SecureDb.ENC_NAME).path + suffix)
            if (f.exists() && !f.renameTo(File(f.path + ".unreadable-" + stamp))) ok = false
        }
        if (ok) app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(ENTRY).commit()
        return ok
    }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    private fun wrap(secret: ByteArray): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key())
        val out = c.iv + c.doFinal(secret)
        return Base64.encodeToString(out, Base64.NO_WRAP)
    }

    private fun unwrap(text: String): ByteArray {
        val raw = Base64.decode(text, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, raw.copyOfRange(0, 12)))
        return c.doFinal(raw, 12, raw.size - 12)
    }
}

object SecureDb {
    const val OLD_NAME = "arshx.db"
    const val ENC_NAME = "arshx_enc.db"

    /** Opens the encrypted database. A database left over from v1.2.1 or older is moved in first, checked, then wiped. */
    fun open(ctx: Context): AppDb {
        val app = ctx.applicationContext
        System.loadLibrary("sqlcipher")
        val factory = SupportOpenHelperFactory(KeyVault.passphrase(app))
        val db = Room.databaseBuilder(app, AppDb::class.java, ENC_NAME)
            .openHelperFactory(factory)
            .addMigrations(*AppDb.MIGRATIONS)
            .build()
        val old = app.getDatabasePath(OLD_NAME)
        if (old.exists()) {
            try { migrate(app, db, old) } catch (_: Exception) { /* keep the old file; try again next start. Nothing is lost. */ }
        }
        return db
    }

    private fun migrate(app: Context, enc: AppDb, old: File) = runBlocking {
        val plain = Room.databaseBuilder(app, AppDb::class.java, OLD_NAME).addMigrations(*AppDb.MIGRATIONS).build()
        try {
            val a = plain.dao()
            val b = enc.dao()
            val convs = a.allConversations(); val msgs = a.allMessagesRaw(); val mems = a.allMemories()
            val docs = a.allDocumentsRaw(); val chunks = a.allChunksRaw(); val prompts = a.allPrompts(); val models = a.allModelsRaw()
            if (b.chatCount() == 0 && b.memoryCount() == 0) {
                convs.forEach { b.insertConversation(it) }
                msgs.forEach { b.insertMessage(it) }
                mems.forEach { b.insertMemory(it) }
                docs.forEach { b.insertDocument(it) }
                chunks.chunked(200).forEach { b.insertChunks(it) }
                prompts.forEach { b.insertPrompt(it) }
                models.forEach { b.insertModel(it) }
            }
            val ok = b.chatCount() == convs.size && b.messageCount() == msgs.size && b.memoryCount() == mems.size && b.documentCount() == docs.size
            if (!ok) throw IllegalStateException("copy check failed")
        } finally {
            plain.close()
        }
        wipe(old)
    }

    /** Overwrites the old readable database with zeros before deleting it. */
    private fun wipe(db: File) {
        for (f in listOf(db, File(db.path + "-wal"), File(db.path + "-shm"), File(db.path + "-journal"))) {
            if (!f.exists()) continue
            try { RandomAccessFile(f, "rw").use { r -> val z = ByteArray(8192); var left = r.length(); r.seek(0); while (left > 0) { val n = minOf(left, z.size.toLong()).toInt(); r.write(z, 0, n); left -= n }; r.fd.sync() } } catch (_: Exception) {}
            f.delete()
        }
    }
}
