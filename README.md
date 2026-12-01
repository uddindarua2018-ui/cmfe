# AttendDesk (Android)

Native Android workforce attendance tracker for **Contai Marine**, built with **Kotlin**, **Jetpack Compose (Material 3)**, **CameraX**, **Play Services Location**, and **Supabase**.

## Features
- **Employee Sign-In**: Email/password authentication backed by Supabase Auth, persistent DataStore session storage, remembered email, and configurable Supabase URL/publishable key in Connection Settings.
- **Live Selfie & GPS Punch Clock**: Front-facing CameraX capture (EXIF-normalized and compressed <= 150 KB JPEG), GPS geofence validation against configured office/marine work locations, real-time IST shift duration ticker, Check-In / Check-Out, and filterable attendance history.
- **Monthly Summary & Payout**: Personal monthly attendance, leave used, absences, leave balance, and estimated payout.
- **Admin Live Monitor**: Real-time workforce dashboard over Supabase Realtime WebSockets (Phoenix Channels v1), live activity stream, signed selfie inspection modal, inline attendance edit dialog, and Realtime SQL publication setup guide.
- **Payroll Report & CSV Export**: Monthly payroll summary table with custom start/end day windows and Android `FileProvider` CSV share export.
- **Admin Control Center**: Attendance history audit, shortfall & month-end settlement, geofence location manager, employee auth linking & role management, manual attendance corrections, leave balance & salary profile management, and monthly leave calendar quotas.

## Build
```bash
gradle assembleDebug
```
The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
