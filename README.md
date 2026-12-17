# MeteoMap

MeteoMap is an Android app that puts weather forecasts for about 2,500 places in Lithuania and nearby countries on an interactive map. Data comes from the public [Lithuanian Hydrometeorological Service API](https://api.meteo.lt/). You sign in with Firebase email/password authentication, pick a place on the map or search for it, and get its current conditions, a 24-hour outlook and a chart of the last 3 days of measurements alongside the next 2 days of forecast.

Built with Kotlin, Jetpack Compose (Material 3), Hilt, Retrofit, Firebase Authentication and MapLibre Native with OpenFreeMap tiles.

<p align="center">
  <img src="docs/screenshots/map-overview.png" alt="Map of Lithuania with forecast places grouped into numbered cluster bubbles" width="240">
  &nbsp;
  <img src="docs/screenshots/forecast.png" alt="Forecast sheet for Šiauliai showing current conditions, weather tiles and the next 24 hours" width="240">
  &nbsp;
  <img src="docs/screenshots/trend-chart.png" alt="Trend chart of measured temperature for the past 3 days and forecast for the next 2" width="240">
</p>

---

## Contents

- [Screenshots](#screenshots)
- [Features](#features)
- [Tech stack](#tech-stack)
- [Getting started](#getting-started)
- [Running the tests](#running-the-tests)
- [Project structure](#project-structure)
- [Architecture](#architecture)
- [Data sources](#data-sources)
- [Security and secrets](#security-and-secrets)
- [Troubleshooting](#troubleshooting)

---

## Screenshots

| Map overview | Search | Municipality filter |
|:---:|:---:|:---:|
| <img src="docs/screenshots/map-overview.png" alt="Map with clustered forecast places, the search bar and country filter chips" width="240"> | <img src="docs/screenshots/search.png" alt="Typing siau suggests Šiaudinė, Šiauduva and Šiauliai" width="240"> | <img src="docs/screenshots/municipality-filter.png" alt="Municipality picker listing municipalities with place counts" width="240"> |
| About 2,500 places clustered at country zoom, with country chips and a count of matching places. | Accent-insensitive search: `siau` finds **Šiauliai**. | Pick a municipality to show only its places. |

| Forecast | Trend chart |
|:---:|:---:|
| <img src="docs/screenshots/forecast.png" alt="Forecast sheet for Šiauliai" width="240"> | <img src="docs/screenshots/trend-chart.png" alt="Measured and forecast temperature chart for Šiauliai" width="240"> |
| Current conditions, weather tiles and the next 24 hours. | 3 days measured at the nearest station, 2 days forecast. |

Screenshots were taken on an Android emulator (1080 × 2400) and scaled to half size.

---

## Features

### Authentication
- Sign in or register with email and password (Firebase Authentication).
- Checks input before contacting Firebase: the email must be well formed and the password at least 6 characters. Firebase errors are turned into readable messages.
- Typed credentials are cleared once you sign in, so the next person on a shared device doesn't find them filled in.
- Signing out wipes all loaded weather data and cancels any requests still in flight.

### Map
- Full-screen MapLibre map using the free, key-less [OpenFreeMap](https://openfreemap.org/) "Liberty" style.
- Places are clustered into numbered bubbles at country zoom and split into individual markers as you zoom in. Place names appear from zoom 9.
- The selected place is highlighted and the map moves it clear of the forecast sheet.
- Markers are drawn as circle layers, which take no part in symbol collision, so they don't flicker while panning.

### Search and filters
- Search that ignores case and accents: `siauliai` finds **Šiauliai**.
- Ranked suggestions: exact name, then name prefix, then word prefix (`akm` → **Naujoji Akmenė**), then a match anywhere in the name, then municipality matches.
- Country filter chips shown as flag emoji, plus a count of how many places match the filters.
- Municipality picker, limited to the selected countries.
- The camera fits whatever the filter matches: a single spot, a bounding box, or back to the country overview when filters are cleared.

### Forecast sheet
- Hero card with the current condition, temperature and "feels like", on a gradient that matches the weather.
- Tiles for wind (with a direction arrow), gusts, humidity, precipitation, cloud cover and pressure.
- Hourly strip for the next 24 hours, in the device's local time.
- **Trend chart** for temperature, wind or rain: the last 72 hours as measured at the nearest weather station (within 40 km), and the next 48 hours of forecast, with a "Now" line between them.

### Error handling
- Loading overlays for places and forecasts.
- Offline detection, both before a request (`ConnectivityChecker`) and from network exceptions (unknown host, connection refused, timeout).
- API errors show the HTTP status and a Retry button.
- Past measurements are optional: if they fail or no station is nearby, the forecast still shows.

### Theming
- Light and dark color schemes that follow the system setting.
- Edge-to-edge layout.
- Content descriptions on the weather tiles for screen readers.

---

## Tech stack

| Area | Library | Version |
|---|---|---|
| Language | Kotlin | 2.3.21 |
| Build | Android Gradle Plugin / Gradle | 8.13.2 / 8.14.3 |
| UI | Jetpack Compose (BOM), Material 3, Material Icons Extended | 2024.12.01 |
| Dependency injection | Hilt (with KSP) | 2.58 |
| Auth | Firebase Authentication (BOM) | 35.3.0 |
| Maps | MapLibre Native Android SDK | 13.8.0 |
| Networking | Retrofit, OkHttp, kotlinx.serialization | 2.11.0 / 4.12.0 / 1.7.3 |
| Async | Kotlin Coroutines and Flow | 1.9.0 |
| Testing | JUnit 4, MockK, kotlinx-coroutines-test, OkHttp MockWebServer | |

All versions are kept in the version catalog, [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

**SDK levels:** `minSdk 26` (Android 8.0), `targetSdk` and `compileSdk 35`, Java/JVM target 17.

---

## Getting started

### Prerequisites

- **Android Studio**, a recent stable release that supports AGP 8.13.
- **JDK 17** or newer (the JDK bundled with Android Studio works).
- **Android SDK Platform 35**, installed through the Android Studio SDK Manager.
- A **Firebase project** (free tier is enough).
- An emulator or device running Android 8.0+ with internet access.

### 1. Clone the repository

```powershell
git clone <repository-url> MeteoMap
```

### 2. Set up Firebase

1. In the [Firebase Console](https://console.firebase.google.com/), create a project (or use an existing one).
2. Add an **Android app** with the package name **`com.example.meteomap`**.
3. Download the generated `google-services.json` and put it at:
   ```
   app/google-services.json
   ```
   This file is gitignored. [`app/google-services.json.example`](app/google-services.json.example) only shows where it goes.
4. Under **Authentication → Sign-in method**, enable **Email/Password**.

> The build won't work without `app/google-services.json`: the `com.google.gms.google-services` Gradle plugin needs it.

### 3. Point Gradle at your Android SDK

Android Studio creates `local.properties` for you when it opens the project. To set it up by hand, copy [`local.properties.example`](local.properties.example) to `local.properties` and set `sdk.dir`:

```properties
sdk.dir=C\:\\Users\\<YOUR_USER>\\AppData\\Local\\Android\\Sdk
```

### 4. Build and run

1. Open the `MeteoMap` folder in Android Studio.
2. Let Gradle sync.
3. Select the `app` run configuration and a device, then click **Run**.

You don't need a map API key: OpenFreeMap tiles are free and need no key, and `api.meteo.lt` is public.

On first launch, choose **Sign up** to create an account, or sign in with an existing Firebase user.

### Command-line builds

The repository has `gradle/wrapper/gradle-wrapper.properties` but not the `gradlew` scripts or `gradle-wrapper.jar`. To build from a terminal, generate them once with a local Gradle install:

```powershell
gradle wrapper
```

Then:

```powershell
.\gradlew.bat assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/`.

---

## Running the tests

The project has JVM unit tests (no emulator or Robolectric needed) under [`app/src/test`](app/src/test/java/com/example/meteomap):

| Test class | What it covers |
|---|---|
| `AuthGuardInterceptorTest` | Requests are blocked without a session, and responses are dropped if the session changes mid-flight (MockWebServer). |
| `MeteoRepositoryImplTest` | Auth enforcement, offline and HTTP error mapping, finding the nearest station, the history time window. |
| `PlaceCatalogTest` | Accent-insensitive search, suggestion ranking, country and municipality facets. |
| `WeatherFilterTest` | Mapping meteo.lt condition codes to categories. |
| `AuthViewModelTest` | Input validation, error mapping, clearing credentials after sign-in. |
| `MapViewModelTest` | Loading places, filtering, selecting a place, resetting state on sign-out or account switch. |
| `PlaceMapDataTest` | GeoJSON feature building and choosing the camera frame for a filter. |

`FakeAuthSessionProvider` in `testing/` is an in-memory auth session for the tests.

Run them from Android Studio (right-click `app/src/test` → **Run Tests**) or, once the wrapper exists:

```powershell
.\gradlew.bat testDebugUnitTest
```

---

## Project structure

```
MeteoMap/
├── app/
│   ├── build.gradle.kts
│   ├── google-services.json.example
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/example/meteomap/
│       │   │   ├── MainActivity.kt            # Shows the auth screen or the map, based on auth state
│       │   │   ├── MeteoMapApplication.kt     # @HiltAndroidApp; initialises MapLibre
│       │   │   ├── data/
│       │   │   │   ├── auth/                  # AuthSessionProvider + Firebase implementation
│       │   │   │   ├── remote/                # Retrofit service, DTOs, AuthGuardInterceptor, ConnectivityChecker
│       │   │   │   └── repository/            # MeteoRepository + implementation
│       │   │   ├── di/AppModule.kt            # Hilt bindings, OkHttp, Retrofit, JSON
│       │   │   ├── domain/model/              # WeatherPlace, PlaceForecast, PlaceHistory, PlaceCatalog, errors
│       │   │   └── ui/
│       │   │       ├── auth/                  # AuthScreen + AuthViewModel
│       │   │       ├── map/                   # MapScreen, PlacesMap, TrendSection, MapViewModel, map helpers
│       │   │       └── theme/                 # Material 3 theme, weather icons and gradients
│       │   └── res/                           # Launcher icon, pin drawable, colors, strings, themes
│       └── test/java/com/example/meteomap/    # JVM unit tests
├── gradle/
│   ├── libs.versions.toml                     # Version catalog
│   └── wrapper/gradle-wrapper.properties
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
└── local.properties.example
```

---

## Architecture

MeteoMap has three layers (UI, domain, data), uses MVVM in the UI, and Hilt supplies the dependencies.

```
┌───────────────────────────── UI (Compose) ─────────────────────────────┐
│  MainActivity ──► AuthScreen ◄── AuthViewModel                         │
│               └─► MapScreen  ◄── MapViewModel (StateFlow<MapUiState>)  │
│                    ├─ PlacesMap (MapLibre)                             │
│                    └─ Forecast sheet + TrendSection                    │
└──────────────────────────────────┬─────────────────────────────────────┘
                                   │ Result<T>
┌──────────────────────────────────▼─────────────────────────────────────┐
│  Domain: WeatherPlace, PlaceForecast, PlaceHistory, PlaceCatalog,      │
│          PlaceFilter, typed errors (Unauthorized / NoInternet / Api)   │
└──────────────────────────────────┬─────────────────────────────────────┘
┌──────────────────────────────────▼─────────────────────────────────────┐
│  Data: MeteoRepositoryImpl ─► MeteoApiService (Retrofit)               │
│                               └─ OkHttp + AuthGuardInterceptor         │
│        FirebaseAuthSessionProvider        AndroidConnectivityChecker   │
└────────────────────────────────────────────────────────────────────────┘
```

### Navigation follows auth state
There's no `NavHost`. `MainActivity` collects `AuthSessionProvider.authState` (a `callbackFlow` over Firebase's `AuthStateListener`) and shows `AuthScreen` when no one is signed in and `MapScreen` when someone is.

### Auth checks in the data layer
Weather data can only be fetched by a signed-in user, and this is checked in two separate places:

1. **`AuthGuardInterceptor`** (OkHttp): rejects the request with `UnauthorizedException` if no user is signed in. After the response comes back, it checks that the same user (same uid) is still signed in. If not, it closes and discards the response.
2. **`MeteoRepositoryImpl.executeProtectedRequest`**: records the session uid before the call and refuses to return the result if the uid changed while the call ran.

So data loaded for one user never reaches another, even if someone signs out or switches accounts during a request.

### Session-scoped UI state
`MapViewModel` is scoped to the Activity, so it outlives a single sign-in. It watches the signed-in uid and, whenever it changes, cancels its running jobs, resets `MapUiState`, and loads places again for the new user. When a request fails with `UnauthorizedException`, the view model doesn't call `signOut()`: after an account switch, that would sign out the *new* user.

### Stale responses
Each kind of load (places, forecast, history) runs in its own `Job`. Starting a new one cancels the previous one, so a slow, outdated response can't overwrite newer state.

### Search performance
`PlaceCatalog` builds normalized search keys (NFD with combining marks removed, lowercased) once per place. Filtering about 2,500 places on every keystroke is then cheap. Municipality names are sorted with a Lithuanian `Collator`. On the map, rebuilding the GeoJSON source and moving the camera both wait for a pause in typing.

### Past measurements from the nearest station
For the trend chart, `fetchPlaceHistory`:
1. loads the station list once and caches it (guarded by a `Mutex`);
2. finds the nearest station by haversine distance and gives up if it's more than **40 km** away;
3. fetches the last 4 UTC days of hourly observations in parallel, treating a `404` as an empty day (a day may have no data yet just after midnight UTC);
4. keeps only the last **72 hours** and sorts them by time.

---

## Data sources

### api.meteo.lt
Base URL: `https://api.meteo.lt/`. The app uses these endpoints:

| Endpoint | Used for |
|---|---|
| `GET /v1/places` | Every forecast place, with coordinates, municipality and country code |
| `GET /v1/places/{placeCode}/forecasts/long-term` | Hourly forecast for one place |
| `GET /v1/stations` | Weather stations (used to find the one nearest a place) |
| `GET /v1/stations/{stationCode}/observations/{yyyy-MM-dd}` | Hourly measurements for one UTC day |

All timestamps are UTC (`yyyy-MM-dd HH:mm:ss`) and are shown in the device's time zone. Condition codes such as `clear`, `partly-cloudy` or `light-rain` are grouped into Clear, Cloudy, Rain, Snow, Thunder and Fog to pick icons and colors.

Read the service's terms of use, including its attribution requirements and request limits, before you distribute the app.

### Map tiles
Vector tiles and the style come from `https://tiles.openfreemap.org/styles/liberty`, built from © OpenStreetMap contributors data. Labels use fonts that the OpenFreeMap glyph server provides (MapLibre's default "Open Sans Regular" isn't one of them).

---

## Security and secrets

These are gitignored and must never be committed:

| File | Purpose |
|---|---|
| `app/google-services.json` | Firebase project configuration |
| `local.properties` | Local SDK path |
| `secrets.properties` | Reserved for local secrets |
| `*.jks`, `*.keystore` | Signing keys |

Only the `*.example` templates are tracked.

Other notes:
- HTTP logging is set to `BASIC` in debug builds and turned off in release builds.
- The app only asks for the `INTERNET` and `ACCESS_NETWORK_STATE` permissions.

---

## Troubleshooting

| Problem | Fix |
|---|---|
| Gradle sync fails with *File google-services.json is missing* | Put your Firebase config at `app/google-services.json`. |
| Sign-in fails with *This operation is not allowed* | Enable **Email/Password** in Firebase Console → Authentication → Sign-in method. |
| *No internet connection* even though the device is online | The check requires a **validated** network. On an emulator, make sure it can actually reach the internet (try a cold boot). |
| Map is blank or labels are missing | Make sure the device can reach `tiles.openfreemap.org`. |
| The trend chart says there's no station nearby | No meteo.lt station is within 40 km of that place. The forecast is still shown. |
| `gradlew` not found | Generate the wrapper scripts with `gradle wrapper`, or build from Android Studio. |
