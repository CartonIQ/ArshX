package com.arshx.assistant.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val pinned: Boolean = false,
    val folder: String = "",
    val tags: String = "",
)

@Entity(
    tableName = "messages",
    foreignKeys = [ForeignKey(ConversationEntity::class, ["id"], ["conversationId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("conversationId")],
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationId: Long,
    val role: String,  // "user" or "assistant"
    val content: String,
    val createdAt: Long,
    val slot: Long = 0,        // non-zero: this reply is one of several versions of the same answer
    val active: Boolean = true, // only the active version is shown and sent to the model
)

/** Reserved for the personal-memory feature (stage 3), created now so the database never needs a migration. */
@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val createdAt: Long,
    val fromConversationId: Long? = null,
)

@Entity(tableName = "documents")
data class DocumentEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val chars: Int, val createdAt: Long)

@Entity(
    tableName = "chunks",
    foreignKeys = [ForeignKey(DocumentEntity::class, ["id"], ["docId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("docId")],
)
data class ChunkEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val docId: Long, val idx: Int, val text: String)

/** kind 0 = saved prompt (slash command), kind 1 = custom personality. */
@Entity(tableName = "prompts")
data class PromptEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val kind: Int, val name: String, val text: String)

@Entity(tableName = "models")
data class ModelEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val uri: String, val name: String, val size: Long)

@Dao
interface ChatDao {
    @Query("SELECT * FROM conversations WHERE (:folder = '' OR folder = :folder) AND (:q = '' OR title LIKE '%' || :q || '%' OR tags LIKE '%' || :q || '%' OR id IN (SELECT conversationId FROM messages WHERE content LIKE '%' || :q || '%')) ORDER BY pinned DESC, updatedAt DESC")
    fun conversations(q: String, folder: String): Flow<List<ConversationEntity>>

    @Query("SELECT DISTINCT folder FROM conversations WHERE folder != '' ORDER BY folder") fun folders(): Flow<List<String>>
    @Query("UPDATE conversations SET pinned = :pinned, folder = :folder, tags = :tags WHERE id = :id") suspend fun updateChat(id: Long, pinned: Boolean, folder: String, tags: String)

    @Query("SELECT * FROM conversations WHERE id = :id")
    fun conversation(id: Long): Flow<ConversationEntity?>

    @Query("SELECT * FROM messages WHERE conversationId = :id AND active = 1 ORDER BY id")
    fun messages(id: Long): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE conversationId = :id AND active = 1 ORDER BY id")
    suspend fun messagesOnce(id: Long): List<MessageEntity>

    @Insert suspend fun insertConversation(c: ConversationEntity): Long
    @Insert suspend fun insertMessage(m: MessageEntity): Long

    @Query("SELECT * FROM messages WHERE conversationId = :cid AND slot = :slot ORDER BY id") fun variants(cid: Long, slot: Long): Flow<List<MessageEntity>>
    @Query("SELECT * FROM messages WHERE conversationId = :cid AND slot = :slot ORDER BY id") suspend fun variantsOnce(cid: Long, slot: Long): List<MessageEntity>
    @Query("UPDATE messages SET slot = :slot, active = 0 WHERE id = :id") suspend fun archive(id: Long, slot: Long)
    @Query("UPDATE messages SET active = 1 WHERE id = :id") suspend fun activate(id: Long)
    @Query("UPDATE messages SET active = CASE WHEN id = :id THEN 1 ELSE 0 END WHERE conversationId = :cid AND slot = :slot") suspend fun chooseVariant(cid: Long, slot: Long, id: Long)

    @Query("UPDATE conversations SET updatedAt = :now WHERE id = :id") suspend fun touch(id: Long, now: Long)
    @Query("DELETE FROM conversations WHERE id = :id") suspend fun deleteConversation(id: Long)
    @Query("DELETE FROM messages WHERE id = :id") suspend fun deleteMessage(id: Long)
    @Query("DELETE FROM conversations") suspend fun deleteAllConversations()
    /** Auto-cleanup: removes chats not touched since [before]. Pinned chats are kept. Messages go with them (cascade). */
    @Query("DELETE FROM conversations WHERE updatedAt < :before AND pinned = 0") suspend fun deleteOlderThan(before: Long): Int
    @Query("SELECT COUNT(*) FROM memories WHERE LOWER(text) = LOWER(:t)") suspend fun memoryExists(t: String): Int

    @Query("SELECT * FROM conversations ORDER BY updatedAt DESC") suspend fun allConversations(): List<ConversationEntity>
    @Query("SELECT * FROM memories ORDER BY createdAt") suspend fun allMemories(): List<MemoryEntity>
    @Query("SELECT * FROM messages ORDER BY id") suspend fun allMessagesRaw(): List<MessageEntity>
    @Query("SELECT * FROM documents ORDER BY id") suspend fun allDocumentsRaw(): List<DocumentEntity>
    @Query("SELECT * FROM chunks ORDER BY id") suspend fun allChunksRaw(): List<ChunkEntity>
    @Query("SELECT * FROM models ORDER BY id") suspend fun allModelsRaw(): List<ModelEntity>
    @Query("DELETE FROM memories WHERE LOWER(text) LIKE :pat") suspend fun deleteMemoriesLike(pat: String): Int
    @Query("SELECT COUNT(*) FROM conversations") suspend fun chatCount(): Int
    @Query("SELECT COUNT(*) FROM messages") suspend fun messageCount(): Int
    @Query("SELECT COUNT(*) FROM memories") suspend fun memoryCount(): Int
    @Query("DELETE FROM memories") suspend fun deleteAllMemories()

    @Query("SELECT * FROM documents ORDER BY createdAt DESC") fun documents(): Flow<List<DocumentEntity>>
    @Query("SELECT COUNT(*) FROM documents") suspend fun documentCount(): Int
    @Insert suspend fun insertDocument(d: DocumentEntity): Long
    @Insert suspend fun insertChunks(list: List<ChunkEntity>)
    @Query("DELETE FROM documents WHERE id = :id") suspend fun deleteDocument(id: Long)
    @Query("DELETE FROM documents") suspend fun deleteAllDocuments()
    @Query("SELECT * FROM chunks WHERE text LIKE '%' || :w || '%' LIMIT 200") suspend fun chunksContaining(w: String): List<ChunkEntity>
    @Query("SELECT * FROM chunks WHERE docId = :docId AND text LIKE '%' || :w || '%' LIMIT 200") suspend fun chunksContainingIn(docId: Long, w: String): List<ChunkEntity>
    @Query("SELECT * FROM chunks WHERE docId = :docId ORDER BY idx") suspend fun chunksOfDoc(docId: Long): List<ChunkEntity>
    @Query("SELECT name FROM documents WHERE id = :id") suspend fun documentName(id: Long): String?

    @Query("SELECT * FROM prompts ORDER BY kind, name") fun prompts(): Flow<List<PromptEntity>>
    @Query("SELECT * FROM prompts") suspend fun allPrompts(): List<PromptEntity>
    @Insert suspend fun insertPrompt(p: PromptEntity): Long
    @Query("DELETE FROM prompts WHERE id = :id") suspend fun deletePrompt(id: Long)
    @Query("DELETE FROM prompts") suspend fun deleteAllPrompts()

    @Query("SELECT * FROM models ORDER BY id") fun models(): Flow<List<ModelEntity>>
    @Query("SELECT * FROM models WHERE uri = :uri LIMIT 1") suspend fun modelByUri(uri: String): ModelEntity?
    @Insert suspend fun insertModel(m: ModelEntity): Long
    @Query("DELETE FROM models WHERE id = :id") suspend fun deleteModel(id: Long)
    @Query("DELETE FROM models") suspend fun deleteAllModels()

    @Query("SELECT * FROM memories ORDER BY createdAt DESC") fun memories(): Flow<List<MemoryEntity>>
    @Insert suspend fun insertMemory(m: MemoryEntity): Long
    @Query("DELETE FROM memories WHERE id = :id") suspend fun deleteMemory(id: Long)
}

internal val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE messages ADD COLUMN slot INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE messages ADD COLUMN active INTEGER NOT NULL DEFAULT 1")
    }
}

internal val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE conversations ADD COLUMN pinned INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE conversations ADD COLUMN folder TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE conversations ADD COLUMN tags TEXT NOT NULL DEFAULT ''")
        db.execSQL("CREATE TABLE IF NOT EXISTS documents (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, chars INTEGER NOT NULL, createdAt INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS chunks (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, docId INTEGER NOT NULL, idx INTEGER NOT NULL, text TEXT NOT NULL, FOREIGN KEY(docId) REFERENCES documents(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_chunks_docId ON chunks (docId)")
        db.execSQL("CREATE TABLE IF NOT EXISTS prompts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, kind INTEGER NOT NULL, name TEXT NOT NULL, text TEXT NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS models (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, uri TEXT NOT NULL, name TEXT NOT NULL, size INTEGER NOT NULL)")
    }
}

@Database(
    entities = [ConversationEntity::class, MessageEntity::class, MemoryEntity::class, DocumentEntity::class, ChunkEntity::class, PromptEntity::class, ModelEntity::class],
    version = 3, exportSchema = false,
)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): ChatDao

    companion object {
        val MIGRATIONS: Array<Migration> get() = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
        /** The database is always encrypted (SQLCipher). See SecureDb.kt. */
        fun create(ctx: Context): AppDb = SecureDb.open(ctx)
        /** Used only when the encrypted database cannot be opened, so the app can still start and explain the problem. */
        fun temporary(ctx: Context): AppDb = Room.inMemoryDatabaseBuilder(ctx.applicationContext, AppDb::class.java).build()
    }
}

const val DEFAULT_SYSTEM =
    "You are ArshX, a calm, sharp personal assistant that runs privately on the user's phone. " +
        "Talk like a thoughtful person, not a manual: short natural sentences, plain words, warm but direct. " +
        "Use lists or code blocks only when they really help. If you are not sure, say so instead of guessing."

data class Settings(
    val modelUri: String? = null,
    val modelName: String? = null,
    val modelSize: Long = 0,
    val nCtx: Int = 0,        // 0 = automatic (recommended for this device)
    val threads: Int = 0,     // 0 = automatic
    val maxTokens: Int = 512,
    val temp: Float = 0.7f,
    val personality: String = "everyday",
    val custom: String = "",
    val haiku: Boolean = false,
    val theme: Int = 2,       // 0 system, 1 dark, 2 light
    val reduceEffects: Boolean = false,
    val useMemory: Boolean = true,
    val voiceOn: Boolean = true,
    val speechRate: Float = 1.0f,
    val autoListen: Boolean = true,
    val instantResume: Boolean = false, // saves chat working memory to disk (not encrypted), so it is opt-in
    val useFiles: Boolean = true,
    val vaultLock: Boolean = false,
    val quickAnswers: Boolean = true,  // skip the model's long thinking step
    val fastCores: Boolean = true,     // use only the fast CPU cores
    val haptics: Boolean = true,
    val autoLoad: Boolean = true,      // load the last model when the app starts
    val learn: Boolean = true,         // quietly remember facts the user states about themselves
    val profile: Int = 1,              // 0 Swift, 1 Balanced, 2 Deep
    val cleanDays: Int = 0,            // 0 = keep chats forever, otherwise delete chats older than this many days
    val readAloud: Boolean = false,    // speak replies sentence by sentence while they are written
    val blockCapture: Boolean = false, // block screenshots and hide the app preview in recent apps
    val palette: Int = 6,              // 0 Signal, 1 Parrot Green, 2 Midnight, 3 Dawn, 4 Orange Red
    val wifiOnly: Boolean = true,      // model downloads only on Wi-Fi
    val learnAsk: Boolean = true,      // ask before saving a remembered fact
    val strictOffline: Boolean = false,// ArshX makes no network requests and uses only on-device speech recognition
    val textScale: Float = 1.0f,       // extra text size on top of Android's font size
)

private val Context.dataStore by preferencesDataStore(name = "arshx_settings")

class SettingsStore(private val ctx: Context) {
    private object K {
        val uri = stringPreferencesKey("model_uri")
        val name = stringPreferencesKey("model_name")
        val size = longPreferencesKey("model_size")
        val ctx = intPreferencesKey("n_ctx")
        val threads = intPreferencesKey("threads")
        val maxTok = intPreferencesKey("max_tokens")
        val temp = floatPreferencesKey("temp")
        val persona = stringPreferencesKey("personality")
        val custom = stringPreferencesKey("custom")
        val haiku = booleanPreferencesKey("haiku")
        val theme = intPreferencesKey("theme")
        val reduce = booleanPreferencesKey("reduce_effects")
        val useMem = booleanPreferencesKey("use_memory")
        val voiceOn = booleanPreferencesKey("voice_on")
        val rate = floatPreferencesKey("speech_rate")
        val auto = booleanPreferencesKey("auto_listen")
        val resume = booleanPreferencesKey("instant_resume_v2")
        val learnAsk = booleanPreferencesKey("learn_ask")
        val strict = booleanPreferencesKey("strict_offline")
        val textScale = floatPreferencesKey("text_scale")
        val useFiles = booleanPreferencesKey("use_files")
        val vault = booleanPreferencesKey("vault_lock")
        val quick = booleanPreferencesKey("quick_answers")
        val fast = booleanPreferencesKey("fast_cores")
        val haptics = booleanPreferencesKey("haptics")
        val autoLoad = booleanPreferencesKey("auto_load")
        val learn = booleanPreferencesKey("learn")
        val profile = intPreferencesKey("profile")
        val cleanDays = intPreferencesKey("clean_days")
        val readAloud = booleanPreferencesKey("read_aloud")
        val draft = stringPreferencesKey("draft")
        val blockCap = booleanPreferencesKey("block_capture")
        val palette = intPreferencesKey("palette_v3")
        val wifiOnly = booleanPreferencesKey("wifi_only")
    }

    val flow: Flow<Settings> = ctx.dataStore.data.map { p ->
        Settings(
            modelUri = p[K.uri], modelName = p[K.name], modelSize = p[K.size] ?: 0L,
            nCtx = p[K.ctx] ?: 0, threads = p[K.threads] ?: 0, maxTokens = p[K.maxTok] ?: 512,
            temp = p[K.temp] ?: 0.7f, personality = p[K.persona] ?: "everyday", custom = p[K.custom] ?: "",
            haiku = p[K.haiku] ?: false, theme = p[K.theme] ?: 2, reduceEffects = p[K.reduce] ?: false,
            useMemory = p[K.useMem] ?: true, voiceOn = p[K.voiceOn] ?: true, speechRate = p[K.rate] ?: 1.0f, autoListen = p[K.auto] ?: true, instantResume = p[K.resume] ?: false, useFiles = p[K.useFiles] ?: true, vaultLock = p[K.vault] ?: false,
            quickAnswers = p[K.quick] ?: true, fastCores = p[K.fast] ?: true, haptics = p[K.haptics] ?: true,
            autoLoad = p[K.autoLoad] ?: true, learn = p[K.learn] ?: true, profile = p[K.profile] ?: 1,
            cleanDays = p[K.cleanDays] ?: 0, readAloud = p[K.readAloud] ?: false,
            blockCapture = p[K.blockCap] ?: false, palette = p[K.palette] ?: 6, wifiOnly = p[K.wifiOnly] ?: true,
            learnAsk = p[K.learnAsk] ?: true, strictOffline = p[K.strict] ?: false, textScale = p[K.textScale] ?: 1.0f,
        )
    }

    suspend fun draft(): String = ctx.dataStore.data.first()[K.draft] ?: ""
    suspend fun setDraft(v: String) { ctx.dataStore.edit { if (v.isEmpty()) it.remove(K.draft) else it[K.draft] = v.take(8000) } }
    suspend fun setAutoLoad(v: Boolean) { ctx.dataStore.edit { it[K.autoLoad] = v } }
    suspend fun setLearn(v: Boolean) { ctx.dataStore.edit { it[K.learn] = v } }
    suspend fun setProfile(v: Int) { ctx.dataStore.edit { it[K.profile] = v } }
    suspend fun setCleanDays(v: Int) { ctx.dataStore.edit { it[K.cleanDays] = v } }
    suspend fun setReadAloud(v: Boolean) { ctx.dataStore.edit { it[K.readAloud] = v } }
    suspend fun setBlockCapture(v: Boolean) { ctx.dataStore.edit { it[K.blockCap] = v } }
    suspend fun setPalette(v: Int) { ctx.dataStore.edit { it[K.palette] = v } }
    suspend fun setWifiOnly(v: Boolean) { ctx.dataStore.edit { it[K.wifiOnly] = v } }
    suspend fun setLearnAsk(v: Boolean) { ctx.dataStore.edit { it[K.learnAsk] = v } }
    suspend fun setStrictOffline(v: Boolean) { ctx.dataStore.edit { it[K.strict] = v } }
    suspend fun setTextScale(v: Float) { ctx.dataStore.edit { it[K.textScale] = v.coerceIn(0.85f, 1.4f) } }

    suspend fun setModel(uri: String, name: String, size: Long) {
        ctx.dataStore.edit { it[K.uri] = uri; it[K.name] = name; it[K.size] = size; it.remove(K.ctx) }
    }
    suspend fun setCtx(v: Int) { ctx.dataStore.edit { it[K.ctx] = v } }
    suspend fun setThreads(v: Int) { ctx.dataStore.edit { it[K.threads] = v } }
    suspend fun setMaxTokens(v: Int) { ctx.dataStore.edit { it[K.maxTok] = v } }
    suspend fun setTemp(v: Float) { ctx.dataStore.edit { it[K.temp] = v } }
    suspend fun setPersonality(v: String) { ctx.dataStore.edit { it[K.persona] = v } }
    suspend fun setCustom(v: String) { ctx.dataStore.edit { it[K.custom] = v } }
    suspend fun setHaiku(v: Boolean) { ctx.dataStore.edit { it[K.haiku] = v } }
    suspend fun setTheme(v: Int) { ctx.dataStore.edit { it[K.theme] = v } }
    suspend fun setReduce(v: Boolean) { ctx.dataStore.edit { it[K.reduce] = v } }
    suspend fun setUseMemory(v: Boolean) { ctx.dataStore.edit { it[K.useMem] = v } }
    suspend fun setVoiceOn(v: Boolean) { ctx.dataStore.edit { it[K.voiceOn] = v } }
    suspend fun setSpeechRate(v: Float) { ctx.dataStore.edit { it[K.rate] = v } }
    suspend fun setAutoListen(v: Boolean) { ctx.dataStore.edit { it[K.auto] = v } }
    suspend fun setInstantResume(v: Boolean) { ctx.dataStore.edit { it[K.resume] = v } }
    suspend fun setUseFiles(v: Boolean) { ctx.dataStore.edit { it[K.useFiles] = v } }
    suspend fun setVaultLock(v: Boolean) { ctx.dataStore.edit { it[K.vault] = v } }
    suspend fun setQuickAnswers(v: Boolean) { ctx.dataStore.edit { it[K.quick] = v } }
    suspend fun setFastCores(v: Boolean) { ctx.dataStore.edit { it[K.fast] = v } }
    suspend fun setHaptics(v: Boolean) { ctx.dataStore.edit { it[K.haptics] = v } }
    suspend fun clearModel() { ctx.dataStore.edit { it.remove(K.uri); it.remove(K.name); it.remove(K.size); it.remove(K.ctx) } }
    suspend fun clearAll() { ctx.dataStore.edit { it.clear() } }
}
