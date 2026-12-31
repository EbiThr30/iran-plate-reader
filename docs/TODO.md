# LPI — چک‌لیست پذیرش مهندسی (وضعیت فعلی)

نسخه آفلاین مهندسی، داده مصنوعی و بازبینی انسانی؛ [نسخه قبلی](https://github.com/EbiThr30/iran-plate-reader/blob/21436426c7e5d3e34cca7021b0e060a3e9d55e31/docs/TODO.md) در Git محفوظ است.

| شماره | معیار پذیرش | وضعیت واقعی |
|---|---|---|
| ۱ | ترکیب شاخه‌ها | ✅ V4/V5، ممیزی و PR15 در main ادغام شده‌اند؛ ادغام دوباره ممنوع. |
| ۲ | پاک‌سازی Git | ✅ PR16، ۲۲ gitlink حذف از درخت Git؛ صفر gitlink در SHA فعلی، شاخه/پوشه محلی حذف نشده. |
| ۳ | Build/Lint/CI | ✅ [#155](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52868437258) روی `21436426`، همه چهار job موفق. |
| ۴ | تست‌ها | ✅ ۲۷۳ JVM، ۵۸ Python، ۴۵ Emulator، ۲۴ اسکرین‌شات واقعی؛ مصنوعی غیرشناسایی‌کننده. |
| ۵ | فایل نصب | ✅ [APK دقیق #155](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52868437258/artifacts/18290810177)، هش در [شواهد](CURRENT_ENGINEERING_STATUS.md). |
| ۶ | حقوق مدل و داده | ⛔ پذیرش ریسک مالک SIGNED، حقوق upstream NOT VERIFIED، گیت مدل BLOCKED. |
| ۷ | دقت واقعی/استنتاج/RAM گوشی | ⛔ NOT MEASURED؛ اندازه‌گیری Decoder روی Emulator جایگزین نیست. |
| ۸ | پذیرش S21 و گوشی قدیمی Android 10 | ⬜ [PHONE_TEST](PHONE_TEST.md) با ورودی کنترل‌شده غیرشناسایی‌کننده. |
| ۹ | فعال‌سازی یا انتشار عملیاتی | ⛔ خارج از دامنه، تأیید نشده. |

پروژه در وضعیت مهندسی تست‌شده است، نه پلاک‌خوان عملیاتی یا محصول منتشرشده.
