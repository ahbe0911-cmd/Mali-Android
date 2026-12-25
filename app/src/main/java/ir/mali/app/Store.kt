package ir.mali.app

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.io.FileNotFoundException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

object Store {
    private val state = MutableStateFlow<List<Item>>(emptyList())
    val items = state.asStateFlow()
    private var loaded = false
    private fun file(c: Context) = AtomicFile(File(c.filesDir, "mali.json"))

    @Synchronized fun load(c: Context) {
        if (loaded) return
        state.value = try {
            decode(file(c).readFully().decodeToString())
        } catch (e: FileNotFoundException) {
            emptyList()
        }
        loaded = true
    }

    @Synchronized fun update(c: Context, change: (List<Item>) -> List<Item>) {
        load(c)
        val next = change(state.value).sortedBy { it.due }
        validate(next)
        val f = file(c)
        val out = f.startWrite()
        try {
            out.write(encode(next).toByteArray())
            f.finishWrite(out)
        } catch (e: Exception) {
            f.failWrite(out)
            throw e
        }
        state.value = next
    }

    private fun validate(list: List<Item>) {
        require(list.map { it.id }.toSet().size == list.size)
        require(list.all { it.amount in 1..1_000_000_000_000L && it.title.isNotBlank() })
        list.forEach { Jalali.toDate(it.date) }
    }

    fun encode(list: List<Item>): String {
        validate(list)
        val array = JSONArray()
        list.forEach {
            array.put(JSONObject().put("id", it.id).put("series", it.series).put("title", it.title)
                .put("bank", it.bank).put("amount", it.amount).put("due", it.due)
                .put("paidAt", it.paidAt ?: JSONObject.NULL).put("repeatDay", it.repeatDay))
        }
        return JSONObject().put("version", 1).put("items", array).toString()
    }

    fun decode(text: String): List<Item> {
        val root = JSONObject(text)
        require(root.getInt("version") == 1)
        val a = root.getJSONArray("items")
        val list = List(a.length()) { i ->
            val o = a.getJSONObject(i)
            Item(o.getLong("id"), o.getLong("series"), o.getString("title"), o.getString("bank"),
                o.getLong("amount"), o.getLong("due"), if (o.isNull("paidAt")) null else o.getLong("paidAt"), o.optInt("repeatDay", 0))
        }
        validate(list)
        return list
    }
}
