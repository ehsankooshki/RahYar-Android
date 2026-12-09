# نقشه فنی پیشنهادی

## اپ اندروید
- Kotlin + Jetpack Compose
- MVVM یا Clean Architecture سبک
- Navigation Compose
- Repository pattern
- DataStore برای تنظیمات محلی
- Room برای ذخیره‌سازی آفلاین منتخب‌ها و تاریخچه

## Backend (پیشنهاد اولیه)
- REST API
- PostgreSQL + PostGIS برای داده‌های مکانی
- احراز هویت امن و نقش‌های کاربری
- ثبت رویدادها و لاگ عملیاتی

## دامنه‌های داده
- users, user_preferences
- cities, places, categories
- transport_modes, lines, stations, stop_times
- routes, route_legs, saved_places, trip_history
- businesses, campaigns, geofences, ad_events
- reservations, tickets, reservation_payments

## ملاحظات
- ارائه‌دهنده نقشه و مسیریابی باید قبل از پیاده‌سازی نهایی انتخاب شود.
- برای حمل‌ونقل عمومی، دسترسی به داده معتبر و به‌روز هر شهر ضروری است.
- برای رزرو، API یا قرارداد اتصال با ارائه‌دهنده لازم است.
- پرداخت باید از مسیر درگاه مجاز و پس از بررسی الزامات حقوقی انجام شود.
