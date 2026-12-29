# مسیر درست
از checkout شناخته‌شده دستورهای git --no-optional-locks status --short --branch و git worktree list --porcelain و git branch -vv را بخوان. اگر pelak والد است فقط checkoutهای مستقیم مورد انتظار را بررسی کن. پس از مرور اسکریپت در PowerShell اجرا کن
```powershell
& (Join-Path $Kit 'PRECHECK.ps1') -Repo $Repo
```
$Kit مسیر مطلق استخراج و $Repo مسیر checkout واقعی است. اگر script مجاز نبود دستورهای خواندنی آن را جدا اجرا کن. آدرس origin را محلی بدون چاپ credential با EbiThr30/iran-plate-reader مقایسه کن. remote tracking محلی ممکن است قدیمی باشد. مسیر مستقل clone دیگر در worktree list ظاهر نمی‌شود. اگر branch محلی هست ولی مسیر فعال ندارد و مالکیت و تازه بودن آن قطعی است، فقط با اجازه ساخت مسیر، از ریشه واقعی و مقصد تازه بیرون مخزن git worktree add <new-sibling-path> kilo/continuous-dev را اجرا کن. در ابهام WAIT. هیچ -b یا force و switch روی main نزن.
برای هر دستور مسیر مطلق مجاز را با git -C یا Push-Location و finally Pop-Location تثبیت کن. قبل از نوشتن، ریشه، branch، HEAD، تغییرات staged و unstaged، نویسنده فعال، lock و فرایندهای Gradle را کنترل کن. تغییر ناشناس را دست نزن. در قطع قبلی چه بسا فرمان محلی تمام شده باشد. تغییرات ناشناس یا مسیر نامطمئن مجوز commit نیست.
## بررسی محلی مالک پیش از هر تصمیم درباره انتشار
از هر ریشه واقعی جداگانه git status -sb و git branch --show-current و git worktree list و git log -3 --oneline را فقط روی دستگاه خود بررسی کنید. متن پیام‌ها و مسیرهای حساس را منتشر نکنید. برای git remote -v فقط کنترل زیر را اجرا کنید که URL را نمایش نمی‌دهد. اگر نتیجه False یا نامعلوم بود ادامه ندهید. عامل اجازه push حتی از نوع عادی ندارد. هرگز force push نکنید.
~~~powershell
$rows = @(git --no-optional-locks remote -v 2>$null)
if ($LASTEXITCODE -ne 0) { throw 'Remote check failed' }
$origins = @($rows | Where-Object { $_ -match '^origin\s+' })
$ok = @($origins | Where-Object { $_ -match '^origin\s+(https://github\.com/|git@github\.com:)EbiThr30/iran-plate-reader(\.git)?\s+\((fetch|push)\)$' })
($origins.Count -eq 2 -and $ok.Count -eq 2)
~~~
قبل از PRECHECK هویت checkout را کنترل کنید. main در UI یا حذف شمارنده فقط نشانه است. در مسیر Kilo هم کنترل مجدد کنید. در صورت مجوز و اتصال، git ls-remote --heads https://github.com/EbiThr30/iran-plate-reader.git refs/heads/kilo/continuous-dev را با HEAD مقایسه کنید. اگر object موجود است git rev-list --left-right --count <remoteSHA>...HEAD را اجرا کنید. مقدار سمت راست تعداد commit فقط محلی است. در صورت نبود object یا اینترنت وضعیت انتشار UNKNOWN است. برای ادامه امن محلی به شواهد مالکیت تکیه کنید. در واگرایی توقف و گزارش، بدون pull یا reset.
