package com.example.contactwidget.data

import android.content.Context
import android.provider.ContactsContract.CommonDataKinds.Phone
import com.example.contactwidget.model.ContactGroup
import com.example.contactwidget.model.ContactItem

object ContactsRepository {

    /** كل جهة مرة واحدة، وجوّاها كل أرقامها (من غير تكرار نفس الرقم) */
    fun loadGroups(context: Context): List<ContactGroup> {
        val projection = arrayOf(
            Phone.CONTACT_ID,
            Phone._ID,
            Phone.DISPLAY_NAME_PRIMARY,
            Phone.NUMBER,
            Phone.PHOTO_THUMBNAIL_URI,
        )
        val names = LinkedHashMap<Long, String>()
        val numbers = LinkedHashMap<Long, MutableList<ContactItem>>()
        val seenKeys = HashMap<Long, MutableSet<String>>()

        context.contentResolver.query(
            Phone.CONTENT_URI,
            projection,
            null,
            null,
            "${Phone.DISPLAY_NAME_PRIMARY} COLLATE NOCASE ASC",
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val contactId = cursor.getLong(0)
                val rowId = cursor.getLong(1)
                val name = cursor.getString(2) ?: ""
                val number = cursor.getString(3)?.takeIf { it.isNotBlank() } ?: continue
                val photo = cursor.getString(4)

                // نفس الرقم بصيغ مختلفة (بمسافات أو +20) بيتحسب مرة واحدة
                val key = number.filter { it.isDigit() }.ifEmpty { number }
                val seen = seenKeys.getOrPut(contactId) { HashSet() }
                if (!seen.add(key)) continue

                names.putIfAbsent(contactId, name)
                numbers.getOrPut(contactId) { ArrayList() }.add(
                    ContactItem(id = rowId, name = name, number = number, photoUri = photo)
                )
            }
        }

        return names.map { (id, name) ->
            ContactGroup(contactId = id, name = name, numbers = numbers[id].orEmpty())
        }
    }
}
