# Worktree reference inventory / شناسنامهٔ ارجاع‌های داخلی

تاریخ بررسی: 2026-12-31 (Asia/Tehran)
مخزن: https://github.com/EbiThr30/iran-plate-reader
خط پایه: [main `9dd48349da5ac57e72118bf30fdcdd00f550e41e`](https://github.com/EbiThr30/iran-plate-reader/commit/9dd48349da5ac57e72118bf30fdcdd00f550e41e)

## خلاصه

در تغییرات بعد از ادغام PR15 (`bbfeee35f435450b8b510f594099fc8b5365c14b`) تعداد ۲۲ مسیر با mode `160000` در درخت Git ظاهر شده است. این‌ها **gitlink** هستند؛ یعنی هر مسیر به SHA یک مخزن/Worktree اشاره می‌کند، نه یک پوشهٔ معمولی شامل فایل‌های آن مخزن. در همین Snapshot فایل `.gitmodules` وجود ندارد؛ بنابراین URL و روش بازسازی استاندارد Submodule برای آنها تعریف نشده است. وجود ارجاع به معنی Merge کد یا فعال شدن قابلیت نیست. منشأ اضافه شدن آنها از روی مسیرهای نام‌گذاری‌شده و مقایسه با main قبلی مشخص است؛ عمدی یا ناخواسته بودن ثبت را بدون تأیید مالک فرض نمی‌کنیم.

- ۱۹ مورد از ۲۲ SHA در GitHub همین مخزن قابل خواندن بودند: ۱۶ مورد جد مستقیم تاریخچه main هستند، ۳ مورد واگرا هستند؛ ۳ مورد پاسخ 404 داشتند.
- در کنار این ارجاع‌ها، `.codegraph/.gitignore` و `.vscode/settings.json` هم اضافه شده‌اند؛ تنظیمات ابزار توسعه‌اند، نه کد جدید APK.
- هیچ ارجاعی حذف، Merge، فعال یا تغییر داده نشده است. این سند فقط ثبت و دسته‌بندی است. از این ارجاع‌ها نمی‌توان نتیجهٔ اجرای تست یا آماده بودن مدل استخراج کرد.

## جدول شناسنامه

| مسیر در main | SHA ثبت‌شده | کاربرد و منشأ | نسبت به main بررسی‌شده |
|---|---|---|---|
| `b0-fixes` | [`4539d94`](https://github.com/EbiThr30/iran-plate-reader/commit/4539d94691dcb880576fcc06961d8b3397e01cb1) | شاخهٔ قدیمی رفع اشکالات پایه؛ آخرین کامیت، سند وضعیت شاخه را به معماری نگهداری و دفتر کارها متصل کرده است. tip فعلی شاخه `b0-fixes`. | واگرا؛ 2 کامیت فقط در نوک ارجاع، 218 کامیت فقط در main |
| `iran-plate-reader` | [`4bccc58`](https://github.com/EbiThr30/iran-plate-reader/commit/4bccc58dfec1e1d7dd56ec40196bb5ff76c21e79) | نسخهٔ تاریخی تکمیل پروژه؛ آخرین کامیت، شناسنامهٔ نگهداری `claude/finish` را به‌روز کرده است. tip همان شاخهٔ راه‌دور است. | واگرا؛ 2 کامیت فقط در نوک ارجاع، 125 کامیت فقط در main |
| `iran-plate-reader-kilo` | [`637f69d`](https://github.com/EbiThr30/iran-plate-reader/commit/637f69dc1a42577321b8c42aa6a80b094d596d66) | ممیزی مستنداتی Kilo دربارهٔ وضعیت و محدودیت مدل، بدون فعال‌سازی. tip شاخهٔ `kilo/model-audit`؛ مستند تاریخی مستقل است. | واگرا؛ 1 کامیت فقط در نوک ارجاع، 9 کامیت فقط در main |
| `wt/a-deps` | [`f516d9d`](https://github.com/EbiThr30/iran-plate-reader/commit/f516d9d0e9761a075b2e187f8667a01c6bc5cd57) | ممیزی وابستگی‌ها و دارایی‌ها (`docs/audit/A-DEPS.md`)؛ بررسی ایستا، نه نتیجهٔ اجرای Gradle یا تأیید حقوق انتشار. | جد مستقیم main؛ وارد تاریخچه شده |
| `wt/a-spec` | [`547b467`](https://github.com/EbiThr30/iran-plate-reader/commit/547b467a97b554c3d4dc2172213b8b0afaef26f7) | ممیزی مشخصات و محدودهٔ Demo (`docs/audit/A-SPEC.md`)؛ تفکیک نیازهای تاریخی از وضعیت واقعی کد. | جد مستقیم main؛ وارد تاریخچه شده |
| `wt/a-tests` | [`67385fe`](https://github.com/EbiThr30/iran-plate-reader/commit/67385febec026fee6ab9477b2c5e9ce965d1187f) | ممیزی تست‌ها و ماتریس اسکرین‌شات (`docs/audit/A-TESTS.md`)؛ بررسی ایستا، نه اجرای واقعی تست. | جد مستقیم main؛ وارد تاریخچه شده |
| `wt/a-ux` | [`a7387ea`](https://github.com/EbiThr30/iran-plate-reader/commit/a7387eac90bf3ac3d0db4186e976545b975b39f1) | ممیزی UX و اسکرین‌شات (`docs/audit/A-UX.md`)؛ تطبیق منوها و رابط با محدودهٔ تعریف‌شده. | جد مستقیم main؛ وارد تاریخچه شده |
| `wt/ipr-media` | [`e3bc048`](https://github.com/EbiThr30/iran-plate-reader/commit/e3bc048b8eef5d330bacdc74ceb65ac6827fa541) | شاخهٔ تاریخی media/test؛ آخرین کامیت مربوط به مشکل کامپایل تست بود و تعدادی تست وابسته به پایگاه داده غیرفعال شده بودند. این رویکرد معیار پذیرش فعلی نیست. | جد مستقیم main؛ وارد تاریخچه شده |
| `wt/ipr-review` | [`a453814`](https://github.com/EbiThr30/iran-plate-reader/commit/a453814ceb02d4bfbe873b67965f93528a041249) | ممیزی اولیهٔ مخزن و خط پایه (`docs/PHASE0_FORENSICS.md`). | جد مستقیم main؛ وارد تاریخچه شده |
| `wt/ipr-ui` | [`d62ae58`](https://github.com/EbiThr30/iran-plate-reader/commit/d62ae588e2a9e2dbb849139ad64720765319e833) | تلاش تاریخی اصلاح کامپایل UI در صفحات History و Settings و رابط‌های مرتبط. | جد مستقیم main؛ وارد تاریخچه شده |
| `wt/review-domain` | [`d10282d`](https://github.com/EbiThr30/iran-plate-reader/commit/d10282dce5a69fa2c4332b25f83763942fe4e1bf) | پایه‌های محدود Demo و قراردادهای دادهٔ آزمایشی؛ این ارجاع به معنی فعال‌سازی قابلیت واقعی نیست. | جد مستقیم main؛ وارد تاریخچه شده |
| `wt/review-emu` | [`163c29f`](https://github.com/EbiThr30/iran-plate-reader/commit/163c29f9f7b8ede0322fd59f182cb8714ac6d98f) | بررسی سلامت Emulator و هماهنگی استفاده از محیط تست؛ آخرین تغییر در ابزارهای تست دستگاه مجازی. | جد مستقیم main؛ وارد تاریخچه شده |
| `wt/w0-proof` | [`9591699`](https://github.com/EbiThr30/iran-plate-reader/commit/959169950242650b681e873b099ffb711c70f4de) | بازآرایی تاریخی کد و شواهد تست؛ آخرین کامیت شامل گزارش تست و فایل‌های نمونه/خروجی بود. گزارش قدیمی با تست فعلی جایگزین نمی‌شود. | جد مستقیم main؛ وارد تاریخچه شده |
| `wt/wp-database` | `44f7693049f7ec23a801c9f488c24ecca7961409` | از نام مسیر به پایگاه داده مربوط به نظر می‌رسد؛ شیء کامیت در API موجود نبود و محتوای واقعی تأیید نشده است. | نامشخص؛ API 404 |
| `wt/wp-demo-scope` | [`193c100`](https://github.com/EbiThr30/iran-plate-reader/commit/193c10036880f255d838876a619474cc97ea8c14) | محدودهٔ Demo و تم؛ کنترل‌های نسل بعد در آن زمان کنار گذاشته شده‌اند. | جد مستقیم main؛ وارد تاریخچه شده |
| `wt/wp-domain` | [`1235ba1`](https://github.com/EbiThr30/iran-plate-reader/commit/1235ba16a4145d913c9afb93170868a9042ae21f) | قراردادهای دامنهٔ آزمایشی؛ کامیت تاریخی مرتبط با سازگاری داده‌های زمانی. این کار مدرک فعال بودن مدل نیست. | جد مستقیم main؛ وارد تاریخچه شده |
| `wt/wp-emu` | [`2ff1949`](https://github.com/EbiThr30/iran-plate-reader/commit/2ff19493214955a7cbd0575bd4c2d08c1d50814a) | بررسی سلامت Emulator؛ آخرین تغییر، جلوگیری از اجرای چک روی دستگاه غیرمجازی. | جد مستقیم main؛ وارد تاریخچه شده |
| `wt/wp-fusion` | [`a506828`](https://github.com/EbiThr30/iran-plate-reader/commit/a506828c59b07c609af0a14b30cca5655e78e99d) | آزمایش تاریخی در ماژول Fusion؛ فقط شناسنامهٔ ارجاع و وضعیت Git ثبت شده، توسعه یا فعال‌سازی آن بخشی از این ممیزی نیست. | جد مستقیم main؛ وارد تاریخچه شده |
| `wt/wp-parser` | [`eae9930`](https://github.com/EbiThr30/iran-plate-reader/commit/eae993003691a5a5b8b46208f313256dca13a7ee) | آزمایش تاریخی در ماژول Parser؛ فقط شناسنامهٔ ارجاع و وضعیت Git ثبت شده، نه بهبود یا راه‌اندازی تشخیص. | جد مستقیم main؛ وارد تاریخچه شده |
| `wt/wp-redaction` | `590f824dbfa49718f4e1f08b74454717d3942d97` | از نام مسیر به حفاظت/پوشاندن اطلاعات مربوط به نظر می‌رسد؛ شیء کامیت در API موجود نبود و محتوای واقعی تأیید نشده است. | نامشخص؛ API 404 |
| `wt/wp-synthetic-fixtures` | `d2e448be21f6f09bc3bc9b46dacac41f817c7402` | از نام مسیر به نمونه‌های مصنوعی تست مربوط به نظر می‌رسد؛ شیء کامیت در API موجود نبود و محتوای واقعی تأیید نشده است. | نامشخص؛ API 404 |
| `wt/wp-ui-system` | [`a3bfe1e`](https://github.com/EbiThr30/iran-plate-reader/commit/a3bfe1e60f0a1354306b558738f89b43c2bb2d4e) | اجزای عمومی سیستم UI در Compose؛ آخرین کامیت رفع importهای رابط و تست مؤلفه. | جد مستقیم main؛ وارد تاریخچه شده |

## SHA کامل برای ارجاع دقیق

- `b0-fixes`: `4539d94691dcb880576fcc06961d8b3397e01cb1`
- `iran-plate-reader`: `4bccc58dfec1e1d7dd56ec40196bb5ff76c21e79`
- `iran-plate-reader-kilo`: `637f69dc1a42577321b8c42aa6a80b094d596d66`
- `wt/a-deps`: `f516d9d0e9761a075b2e187f8667a01c6bc5cd57`
- `wt/a-spec`: `547b467a97b554c3d4dc2172213b8b0afaef26f7`
- `wt/a-tests`: `67385febec026fee6ab9477b2c5e9ce965d1187f`
- `wt/a-ux`: `a7387eac90bf3ac3d0db4186e976545b975b39f1`
- `wt/ipr-media`: `e3bc048b8eef5d330bacdc74ceb65ac6827fa541`
- `wt/ipr-review`: `a453814ceb02d4bfbe873b67965f93528a041249`
- `wt/ipr-ui`: `d62ae588e2a9e2dbb849139ad64720765319e833`
- `wt/review-domain`: `d10282dce5a69fa2c4332b25f83763942fe4e1bf`
- `wt/review-emu`: `163c29f9f7b8ede0322fd59f182cb8714ac6d98f`
- `wt/w0-proof`: `959169950242650b681e873b099ffb711c70f4de`
- `wt/wp-database`: `44f7693049f7ec23a801c9f488c24ecca7961409`
- `wt/wp-demo-scope`: `193c10036880f255d838876a619474cc97ea8c14`
- `wt/wp-domain`: `1235ba16a4145d913c9afb93170868a9042ae21f`
- `wt/wp-emu`: `2ff19493214955a7cbd0575bd4c2d08c1d50814a`
- `wt/wp-fusion`: `a506828c59b07c609af0a14b30cca5655e78e99d`
- `wt/wp-parser`: `eae993003691a5a5b8b46208f313256dca13a7ee`
- `wt/wp-redaction`: `590f824dbfa49718f4e1f08b74454717d3942d97`
- `wt/wp-synthetic-fixtures`: `d2e448be21f6f09bc3bc9b46dacac41f817c7402`
- `wt/wp-ui-system`: `a3bfe1e60f0a1354306b558738f89b43c2bb2d4e`

## نحوهٔ خواندن وضعیت

- **جد مستقیم main:** Git ancestry تأیید می‌کند آن کامیت در تاریخچه main وجود دارد؛ این تضمین نمی‌کند همهٔ رفتارهای تاریخی هنوز بدون تغییر موجود باشند. نسخهٔ فعلی کد و CI، مرجع پذیرش است. دوباره Merge نکنید.
- **واگرا:** نوک ارجاع از یک والد مشترک منشعب شده و فقط بخشی از تاریخچه مشترک است؛ مقدار کامیت‌ها، درصد پیشرفت یا کیفیت نیست. سه شاخهٔ b0-fixes، claude/finish و kilo/model-audit دارای نوک مستقل هستند. آخرین کامیت‌های مشاهده‌شده در این سه مرجع، مستنداتی‌اند. هیچ پیشنهاد ادغام تغییرات اجرایی از آنها در این سند وجود ندارد.
- **نامشخص:** ۳ SHA برای API همین مخزن 404 بودند و در فهرست شاخه‌های راه‌دور نوک مطابقی مشاهده نشد؛ از نام مسیر فقط برداشت اولیه ارائه شده، وضعیت محتوا یا Merge تأیید نشده است. برای شناسایی کامل باید مالکِ همان Worktree، مرجع معتبر Git/مستندات آن را ارائه کند. هیچ URL جدیدی حدس زده نشده است.

## شواهد و محدودیت

- مقایسهٔ آخرین تغییرات: https://github.com/EbiThr30/iran-plate-reader/compare/bbfeee35f435450b8b510f594099fc8b5365c14b...9dd48349da5ac57e72118bf30fdcdd00f550e41e
- [ممیزی شاخه‌ها](BRANCH_INTEGRATION_AUDIT.md)، [گزارش ادغام UI](COMBINED_UI_INTEGRATION.md)، [ممیزی وابستگی](audit/A-DEPS.md)، [ممیزی مشخصات](audit/A-SPEC.md)، [ممیزی تست](audit/A-TESTS.md)، [ممیزی UX](audit/A-UX.md)، [وضعیت مهندسی](CURRENT_ENGINEERING_STATUS.md) مکمل این شناسنامه هستند.
- بررسی حاضر فقط دادهٔ Git (مسیر، mode، SHA، پیام کامیت، رابطهٔ اجداد) و مستندات را بررسی کرده است؛ اجرای کد تاریخی، بررسی عملی مدل یا تأیید فیزیکی دستگاه انجام نشده است. CI نسخهٔ 9dd4834 هنگام ثبت این سند در حال اجرا بود: [52864948072](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52864948072).
- وضعیت شناخته‌شدهٔ مهندسی: PR15 در main قبلی ادغام شد؛ CI کامل کاندیدای `9892661` موفق بود. مدل واقعی BLOCKED و حقوق upstream NOT VERIFIED؛ پذیرش S21 و دقت واقعی مدل NOT MEASURED. این فهرست مجوز، فعال‌سازی، یا پیشنهاد توسعهٔ شناسایی/جمع‌آوری نیست.

## تصمیم پاک‌سازی (پس از شناسنامه‌برداری)

طبق درخواست مالک در ادامهٔ بررسی، هر ۲۲ gitlink دقیقاً از درخت نسخهٔ بعدی حذف می‌شوند، نه از فایل‌سیستم محلی و نه از تاریخچه یا شاخه‌های Git. شناسنامهٔ بالا یک Snapshot تاریخی باقی می‌ماند. چهار مسیر ریشه در `.gitignore` اضافه می‌شوند تا checkoutهای محلی دوباره سهواً stage نشوند. هیچ فایل عادی برنامه، Apache/حقوق مدل، گیت یا تنظیمات IDE حذف نمی‌شود. تنظیم CI تنها برای اجرای کامل Emulator روی push این شاخه یا main با نشانگر `[emulator-smoke]` گسترش می‌یابد؛ اجرای دستی قبلی برقرار است. پذیرش فقط پس از دیدن CI واقعی روی SHA دقیق و بررسی اینکه mode-160000 باقی نمانده انجام می‌شود.

این عمل فقط حذف ارجاع از درخت Git است؛ از حذف دستی پوشه‌ها، reset، force-push، پاک کردن worktree یا commit کردن کل پوشهٔ کاری خودداری کنید. برای نگهداری دقیق، تنها مسیرهای عمدی را stage و diff را قبل از commit بازبینی کنید.

## وضعیت اجرای پاک‌سازی (2026-12-31)

PR #16 در `21436426c7e5d3e34cca7021b0e060a3e9d55e31` ادغام شده است. بررسی محلی Git tree این SHA نشان داد هیچ mode-160000 باقی نمانده؛ پوشه یا شاخه محلی حذف نشده است. [CI #155](https://github.com/EbiThr30/iran-plate-reader/actions/runs/52868437258) همه چهار job، از جمله ۴۵ تست مصنوعی Emulator و ۲۴ تصویر را پاس کرده. شناسنامه بالا صرفاً تاریخچه است؛ از روی آن شاخه‌های تاریخی را دوباره ادغام نکنید.
