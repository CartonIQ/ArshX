package com.arshx.assistant.engine

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Exact answers for maths, percentages and unit conversion, worked out in plain code (no AI), so they are always right and instant.
 * Returns null when the message is not one of these, and the model answers as usual.
 */
object Calc {
    private val ci = RegexOption.IGNORE_CASE

    fun tryAnswer(textIn: String): String? {
        val t = textIn.trim().trimEnd('?', '=', '.', ' ')
        if (t.isEmpty() || t.length > 120) return null
        percentOf(t)?.let { return it }
        convert(t)?.let { return it }
        val expr = t.replace(Regex("""^(?:calc(?:ulate)?|what is|what's|whats|solve|compute)\s+""", ci), "")
        if (!expr.replace(Regex("sqrt", ci), "").all { it in "0123456789+-*/xX×÷^%().,  " }) return null
        if (!expr.any { it.isDigit() } || !Regex("""[+\-*/x×÷^%]|sqrt""", ci).containsMatchIn(expr.trimStart('-'))) return null
        val v = try { Parser(expr.replace('×', '*').replace('÷', '/').replace(Regex("""(?<=[0-9)])\s*x\s*(?=[0-9(])""", ci), "*").replace(",", "")).parse() } catch (_: Exception) { return null }
        if (v.isNaN() || v.isInfinite()) return "That is not a number I can work out (for example, dividing by zero)."
        return "$expr = ${fmt(v)}"
    }

    private fun fmt(v: Double): String {
        if (v == Math.rint(v) && Math.abs(v) < 1e15) return BigDecimal(v).setScale(0, RoundingMode.HALF_UP).toPlainString()
        val bd = BigDecimal(v).round(java.math.MathContext(10)).stripTrailingZeros()
        return if (Math.abs(v) >= 1e15 || Math.abs(v) < 1e-6) "%.6g".format(v) else bd.toPlainString()
    }

    private fun percentOf(t: String): String? {
        Regex("""^(?:what is\s+)?(-?[0-9.]+)\s*%\s*of\s*(-?[0-9.,]+)$""", ci).find(t)?.let { m ->
            val p = m.groupValues[1].toDoubleOrNull() ?: return null
            val n = m.groupValues[2].replace(",", "").toDoubleOrNull() ?: return null
            return "${m.groupValues[1]}% of ${m.groupValues[2]} = ${fmt(p * n / 100)}"
        }
        return null
    }

    // ---- recursive descent: + - * / % ^ ( ) and sqrt
    private class Parser(val s: String) {
        var i = 0
        fun parse(): Double { val v = expr(); skip(); if (i != s.length) error("junk"); return v }
        fun skip() { while (i < s.length && s[i] == ' ') i++ }
        fun eat(c: Char): Boolean { skip(); if (i < s.length && s[i] == c) { i++; return true }; return false }
        fun expr(): Double { var v = term(); while (true) { v = if (eat('+')) v + term() else if (eat('-')) v - term() else return v } }
        fun term(): Double { var v = power(); while (true) { v = if (eat('*')) v * power() else if (eat('/')) v / power() else if (eat('%')) v % power() else return v } }
        fun power(): Double { val b = unary(); return if (eat('^')) b.pow(power()) else b }
        fun unary(): Double = if (eat('-')) -unary() else if (eat('+')) unary() else atom()
        fun atom(): Double {
            skip()
            if (s.startsWith("sqrt", i, ignoreCase = true)) { i += 4; return sqrt(atom()) }
            if (eat('(')) { val v = expr(); if (!eat(')')) error("paren"); return v }
            val st = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            if (st == i) error("num")
            return s.substring(st, i).toDouble()
        }
    }

    // ---- units
    private class U(val factor: Double, val kind: String)
    private val units: Map<String, U> = buildMap {
        fun add(kind: String, f: Double, vararg names: String) { for (n in names) put(n, U(f, kind)) }
        add("len", 1.0, "m", "meter", "meters", "metre", "metres")
        add("len", 1000.0, "km", "kilometer", "kilometers", "kilometre", "kilometres")
        add("len", 0.01, "cm", "centimeter", "centimeters")
        add("len", 0.001, "mm", "millimeter", "millimeters")
        add("len", 1609.344, "mi", "mile", "miles")
        add("len", 0.3048, "ft", "foot", "feet")
        add("len", 0.0254, "in", "inch", "inches")
        add("len", 0.9144, "yd", "yard", "yards")
        add("mass", 1.0, "kg", "kilogram", "kilograms", "kilo", "kilos")
        add("mass", 0.001, "g", "gram", "grams")
        add("mass", 0.45359237, "lb", "lbs", "pound", "pounds")
        add("mass", 0.028349523125, "oz", "ounce", "ounces")
        add("vol", 1.0, "l", "liter", "liters", "litre", "litres")
        add("vol", 0.001, "ml", "milliliter", "milliliters")
        add("vol", 3.785411784, "gal", "gallon", "gallons")
        add("speed", 1.0, "kmh", "km/h", "kph")
        add("speed", 1.609344, "mph")
        add("speed", 3.6, "m/s", "mps")
        add("data", 1.0, "b", "byte", "bytes")
        add("data", 1024.0, "kb")
        add("data", 1048576.0, "mb")
        add("data", 1073741824.0, "gb")
        add("data", 1099511627776.0, "tb")
        add("time", 1.0, "s", "sec", "second", "seconds")
        add("time", 60.0, "min", "minute", "minutes")
        add("time", 3600.0, "h", "hr", "hour", "hours")
        add("time", 86400.0, "day", "days")
        for (n in listOf("c", "celsius", "°c")) put(n, U(0.0, "tempC"))
        for (n in listOf("f", "fahrenheit", "°f")) put(n, U(0.0, "tempF"))
        for (n in listOf("k", "kelvin")) put(n, U(0.0, "tempK"))
    }

    private fun convert(t: String): String? {
        val m = Regex("""^(?:convert\s+|how many\s+)?(-?[0-9]+(?:\.[0-9]+)?)\s*([a-z°/]+)\s+(?:to|in|into|=)\s+([a-z°/]+)$""", ci).find(t) ?: return null
        val n = m.groupValues[1].toDouble()
        val a = units[m.groupValues[2].lowercase()] ?: return null
        val b = units[m.groupValues[3].lowercase()] ?: return null
        val out: Double
        if (a.kind.startsWith("temp") || b.kind.startsWith("temp")) {
            if (!a.kind.startsWith("temp") || !b.kind.startsWith("temp")) return null
            val c = when (a.kind) { "tempC" -> n; "tempF" -> (n - 32) * 5 / 9; else -> n - 273.15 }
            out = when (b.kind) { "tempC" -> c; "tempF" -> c * 9 / 5 + 32; else -> c + 273.15 }
        } else {
            if (a.kind != b.kind) return null
            out = n * a.factor / b.factor
        }
        return "${m.groupValues[1]} ${m.groupValues[2]} = ${fmt(out)} ${m.groupValues[3]}"
    }
}
