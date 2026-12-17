# MeteoMap

Android app built with Kotlin, Jetpack Compose, Hilt, Firebase Authentication, MapLibre Native (OpenFreeMap OpenStreetMap tiles), and `api.meteo.lt`.

## Setup (Keeping Secrets Out of Git)

1. Place your Firebase config file at `app/google-services.json` (gitignored).
2. Enable **Email/Password** sign-in in your Firebase Console under **Authentication > Sign-in method**.
3. Open `MeteoMap` in Android Studio, sync Gradle, and run. (No map API key is required — OpenFreeMap vector tiles are free and key-free.)

## Architecture Highlights

- **Data-layer auth enforcement**: `AuthGuardInterceptor` (OkHttp `Interceptor`) and `MeteoRepositoryImpl` both check `AuthSessionProvider.isLoggedIn` before any request to `api.meteo.lt` is sent, throwing `UnauthorizedException` if unauthenticated.
- **Public API**: Fetches `/v1/stations` and `/v1/stations/{code}/observations/latest` in parallel with bounded concurrency (`Semaphore(6)`).
- **Map & Filtering**: Uses MapLibre Native (`org.maplibre.gl:android-sdk`) with OpenFreeMap (`https://tiles.openfreemap.org/styles/liberty`), `GeoJsonSource`, and `SymbolLayer`. Filter markers by weather condition category (`All`, `Clear`, `Cloudy`, `Rain`, `Snow`, `Thunder`, `Fog`) and temperature range (`RangeSlider`). Tap any marker for a `ModalBottomSheet` with full station details.
- **Error & Loading States**: Handles loading overlays, offline detection (`ConnectivityChecker` + network exceptions), and HTTP/API errors with retry.
