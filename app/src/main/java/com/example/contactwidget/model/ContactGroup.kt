package com.example.contactwidget.model

/** جهة اتصال واحدة مع كل أرقامها، عشان الاسم يظهر مرة واحدة */
data class ContactGroup(
    val contactId: Long,
    val name: String,
    val numbers: List<ContactItem>,
)
