package com.example.contactwidget.model

import org.json.JSONArray
import org.json.JSONObject

data class ContactItem(
    val id: Long,
    val name: String,
    val number: String,
    val photoUri: String?,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("number", number)
        .put("photoUri", photoUri ?: JSONObject.NULL)

    companion object {
        fun fromJson(o: JSONObject) = ContactItem(
            id = o.getLong("id"),
            name = o.getString("name"),
            number = o.getString("number"),
            photoUri = if (o.isNull("photoUri")) null else o.getString("photoUri"),
        )

        fun listToJson(list: List<ContactItem>): String =
            JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()

        fun listFromJson(raw: String): List<ContactItem> {
            val arr = JSONArray(raw)
            return (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
        }
    }
}
