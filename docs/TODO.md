# LPI — چک‌لیست پذیرش مهندسی (وضعیت فعلی)

این جدول فقط نسخهٔ آفلاین مهندسی و دادهٔ مصنوعی را پوشش می‌دهد. گزارش پیشین [V2 در تاریخچه](https://github.com/EbiThr30/iran-plate-reader/blob/8eac0923e60a2d6bd9f2ff4384e94dacf74a9bae/docs/TODO.md) محفوظ است.

| شماره | معیار پذیرش | وضعیت واقعی |
|---|---|---|
| ۱ | ترکیب V4/V5 | ✅ ادغام واقعی `16c7c68f`؛ شواهد [#112](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52821960144) |
| ۲ | ممیزی حقوق مدل و فرم تصمیم | ✅ ۷ منبع، ۶ تست مصنوعی؛ [گزارش](LICENSE_SCAN.md) و [فرم](LICENSE_DECISION.md)، تصمیم PENDING |
| ۳ | نسخه ترکیبی فعلی | ✅ [#120](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52826610723)؛ ۲۷۳ واحد، ۵۸ Python، ۴۴ Emulator و ۲۴ تصویر؛ Build/Lint سبز |
| ۴ | main دقیق | ✅ `849af969`؛ tree برابر با منبع #120؛ [#122](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52829330752) فقط Host پاس، Emulator SKIPPED |
| ۵ | فایل نصب تست | ✅ [APK واقعی #120](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52826610723/artifacts/18272706476)، SHA-256 در [شواهد](CURRENT_ENGINEERING_STATUS.md) |
| ۶ | حقوق وزن و داده | ⛔ PENDING، هیچ وزن واقعی فعال نیست |
| ۷ | دقت واقعی، زمان استنتاج، RAM گوشی | ⛔ NOT MEASURED؛ زمان Decoder به معنی زمان مدل نیست |
| ۸ | پذیرش S21 و اندروید ۱۰ | ⬜ [PHONE_TEST](PHONE_TEST.md)، دستگاه واقعی و دادهٔ کنترل‌شده غیرشناسایی‌کننده لازم است |
| ۹ | فعال‌سازی یا انتشار عملیاتی | ⛔ خارج از دامنه و تأیید نشده |

هیچ موردی از موارد ۶ تا ۹ با آزمایش مصنوعی یا برچسب MIT بسته نمی‌شود.
