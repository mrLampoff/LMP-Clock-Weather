# LMP Clock & Weather

Початковий Android-проєкт на Kotlin + Jetpack Compose.

## Що вже є
- Головний екран у стилі мінімалістичного погодного годинника.
- Поточний час і дата українською.
- Реальні погодні дані Open-Meteo: температура, відчутна температура, вологість, вітер, максимум/мінімум і прогноз на 7 днів.
- Автоматичне визначення поточного місцезнаходження.
- Збережені міста для тимчасового перегляду без зміни автоматичної локації віджета.
- Погодинний прогноз, прогноз на 7 днів, якість повітря та сонячний/UV-блок.
- Фонове оновлення погоди через Location Foreground Service та WorkManager.
- Віджет із погодою за автоматично визначеним місцезнаходженням.
- Налаштування одиниць температури (°C/°F) зі збереженням вибору.

## Відкриття
Відкрий цю папку як наявний Gradle-проєкт в AndroidIDE або Android Studio. Потрібен JDK 17 та Android SDK Platform 35. Дочекайся Gradle Sync, потім Build/Run.

## Погодні дані
Використовується безключовий API Open-Meteo: https://open-meteo.com/ . Для публічного комерційного використання перевір умови ліцензії та атрибуції Open-Meteo.

## Примітка
Це вихідний проєкт, не готовий APK. APK збирається локально AndroidIDE/Android Studio після Gradle Sync.
\n## Віджет головного екрана\n- Додано віджет годинника та погоди для Києва.\n- Час і дата оновлюються системним TextClock.\n- Погода оновлюється у фоновому режимі приблизно кожні 30 хвилин (Android WorkManager може відкладати запуск для економії батареї).\n- Щоб додати: затисни порожнє місце на головному екрані → Віджети → LMP Clock & Weather → перетягни віджет.\n

## Візуальні оновлення
- Погодні значки замінені на Flat Design графіку.
- Додана окрема іконка застосунку без тексту.
- Додано нижній системний відступ на головному екрані, щоб підписи не перекривалися навігаційною панеллю Android.

## Version 1.14 audit fixes

- Removed the hard-coded 10 km Desna geolocation override. City names now come from reverse geocoding in both the foreground app and background location service.
- Added `TemperatureUnits` as the shared source for the persisted `use_celsius` preference and Celsius/Fahrenheit conversion.
- Widget temperatures, daily high/low and foreground-service notification temperatures (including hourly forecast) now follow the same °C/°F preference.
- Changing the temperature preference immediately queues a widget refresh and asks the running weather service to rebuild its notification.
- Corrected the Android manifest label XML escaping in the source file and changed CI to validate the manifest rather than patching it during builds.
- Version bumped to 1.14 (versionCode 3).


## Додаткові перевірки аудиту 1.14

- Прибрано автоматичну підстановку координат Києва, якщо Android не повернув актуальне місцезнаходження.
- Якщо геолокація недоступна, застосунок показує зрозуміле повідомлення замість погоди для стороннього міста.
- Збережені координати використовуються лише протягом 6 годин; старі координати не підміняють поточне місце.
- Останні координати від системних провайдерів також відсіюються за віком, а провайдери перевіряються незалежно.
- Головний екран використовує спільний конвертер температури `TemperatureUnits`, як віджет і сповіщення.
- Плейсхолдер віджета більше не містить назву «Десна»; за відсутності актуальної локації показується відповідний статус.
- CI збирає гілки `main` та `audit-1.14`.
