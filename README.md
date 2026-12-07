# CMFE — Contai Marine Employee Attendance System

Real-time employee attendance tracker with live selfie & GPS geofence verification, Supabase Realtime monitoring dashboard, leave ledger, community announcements & chat, and payroll reports.

## Features
- **Punch Clock**: Live IST clock, WebRTC selfie capture (compressed JPEG <= 150 KB), browser GPS geofence verification, and filterable attendance history.
- **Live Attendance Monitor (Admin)**: Real-time WebSocket updates via Supabase Phoenix Channels, staff shift KPIs, selfie verification previews, quick approve/reject, and manual attendance edits with attribution.
- **Community & Notices**: Pinned/scheduled announcements with mandatory read receipts, auto-expiring staff chat (12h/24h), private admin-to-employee DMs, user blocking, and audit logs.
- **Monthly Summary & Payroll**: Monthly attendance/leave totals, net salary breakdown, shortfall settlement calculator, and CSV payroll export.

## Development
```bash
npm install
npm run dev
```
Runs on port `3000`.
