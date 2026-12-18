package com.example.iranplatereader.app

data class DemoVehicle(val title: String, val description: String)

/** In-memory sample content only; it is not a recognition or project repository. */
object DemoRepository {
    val vehicles = listOf(
        DemoVehicle("خودرو نمونه ۱", "پلاک، تصویر و میزان اطمینان واقعی وجود ندارد."),
        DemoVehicle("خودرو نمونه ۲", "این مورد نیز داده نمایشی است."),
    )
    const val history = "پروژه‌ای ذخیره نشده است."
    const val models = "هیچ مدل واقعی نصب یا ارزیابی نشده است؛ نصب و مدیریت مدل در این نسخه فعال نیست."
}
