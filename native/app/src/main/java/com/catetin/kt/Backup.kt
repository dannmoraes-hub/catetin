package com.catetin.kt

import org.json.JSONArray
import org.json.JSONObject

// Format JSON sama persis dengan versi web, jadi cadangan bisa dipindah dua arah.
object Backup {
    fun toJson(d: AppData): String {
        val o = JSONObject().put("app", "catetin").put("v", 1).put("big", d.big)
        o.put("tx", JSONArray(d.tx.map {
            JSONObject().put("id", it.id).put("date", it.date).put("type", it.type).put("amount", it.amount).put("cat", it.cat).put("note", it.note)
        }))
        o.put("cats", JSONArray(d.cats.map { JSONObject().put("id", it.id).put("name", it.name).put("type", it.type) }))
        o.put("budgets", JSONObject().also { b -> d.budgets.forEach { b.put(it.key, it.value) } })
        o.put("wishes", JSONArray(d.wishes.map { w ->
            JSONObject().put("id", w.id).put("name", w.name).put("price", w.price).put("due", w.due).put("prio", w.prio).put("txId", w.txId)
                .put("deposits", JSONArray(w.deposits.map { JSONObject().put("date", it.date).put("amount", it.amount) }))
        }))
        if (d.sampleBudgets) o.put("sampleBudgets", true)
        return o.toString()
    }

    fun parse(text: String): AppData {
        val o = runCatching { JSONObject(text) }.getOrElse { throw IllegalArgumentException("Berkas bukan cadangan yang valid.") }
        return runCatching { read(o) }.getOrElse { throw IllegalArgumentException("Isi berkas cadangan rusak atau bukan dari Catetin.") }
    }

    private fun read(o: JSONObject): AppData {
        require(o.getString("app") == "catetin" && o.getInt("v") == 1)
        val tx = o.getJSONArray("tx").objects().map {
            Tx(it.id("id"), it.date("date"), it.type("type"), it.amount("amount"), it.id("cat"), it.str("note"))
        }
        val cats = o.getJSONArray("cats").objects().map { Cat(it.id("id"), it.str("name"), it.type("type")) }
        val b = o.getJSONObject("budgets")
        val budgets = b.keys().asSequence().associateWith { b.amount(it) }
        val wishes = (o.optJSONArray("wishes") ?: JSONArray()).objects().map { w ->
            val deposits = w.getJSONArray("deposits").objects().map { d ->
                val n = d.whole("amount")
                require(n != 0L && n >= -MAX_AMOUNT && n <= MAX_AMOUNT)
                Deposit(d.date("date"), n)
            }
            require(deposits.sumOf { it.amount } >= 0)
            val due = w.str("due"); require(due.isEmpty() || validDate(due))
            val prio = w.getInt("prio"); require(prio in 1..3)
            val txId = w.str("txId"); require(txId.isEmpty() || isId(txId))
            Wish(w.id("id"), w.str("name"), w.amount("price"), due, prio, txId, deposits)
        }
        val big = runCatching { o.amount("big") }.getOrDefault(500_000L)
        return AppData(tx, cats, budgets, big, wishes, o.optBoolean("sampleBudgets", false))
    }

    private fun isId(s: String) = Regex("^[\\w-]{1,40}$").matches(s)
    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
    private fun JSONObject.str(k: String) = get(k) as String
    private fun JSONObject.id(k: String) = str(k).also { require(isId(it)) }
    private fun JSONObject.date(k: String) = str(k).also { require(validDate(it)) }
    private fun JSONObject.type(k: String) = str(k).also { require(it == "in" || it == "out") }
    private fun JSONObject.whole(k: String): Long {
        val n = get(k) as Number
        require(n.toDouble() == n.toLong().toDouble())
        return n.toLong()
    }
    private fun JSONObject.amount(k: String) = whole(k).also { require(it in 1..MAX_AMOUNT) }
}
