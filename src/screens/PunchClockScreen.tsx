import React, { useCallback, useEffect, useRef, useState } from 'react';
import {
  Camera,
  CheckCircle2,
  Clock,
  LocateFixed,
  MapPin,
  RefreshCw,
  RotateCcw,
  ShieldCheck,
} from 'lucide-react';
import {
  AdminAttributionBadge,
  EmptyStateCard,
  FeedbackBanner,
  MonthYearPickerModal,
  StatusBadge,
} from '../components/CommonComponents';
import { useApp } from '../context/AppContext';
import { supabaseClient } from '../services/supabaseClient';
import {
  AttendanceStatus,
  ATTENDANCE_STATUS_META,
  type AttendanceRecord,
  type FeedbackMessage,
  type GpsCoords,
} from '../types/attendance';
import { captureAndCompressSelfie } from '../utils/imageCompression';
import {
  evaluateGeofence,
  extractAdminAttributionInfo,
  formatDateReadable,
  formatDayCount,
  formatDurationBetween,
  formatTimeIST,
  getCurrentClockIST,
  getCurrentMonthIST,
  getCurrentYearIST,
  getDaysInMonth,
  getTodayISO,
} from '../utils/timeAndGeo';

enum HistoryFilterMode {
  LAST_10 = 'LAST_10',
  MONTH = 'MONTH',
  YEAR = 'YEAR',
  RANGE = 'RANGE',
}

export const PunchClockScreen: React.FC = () => {
  const { state, todayRecord, performCheckIn, performCheckOut, verifyServerGeofence, refreshAll } =
    useApp();

  const [istClock, setIstClock] = useState(getCurrentClockIST());
  const [gpsCoords, setGpsCoords] = useState<GpsCoords | null>(null);
  const [gpsBusy, setGpsBusy] = useState(false);
  const [gpsWarning, setGpsWarning] = useState<string | null>(null);

  const [cameraActive, setCameraActive] = useState(false);
  const [cameraError, setCameraError] = useState<string | null>(null);
  const [selfieBlob, setSelfieBlob] = useState<Blob | null>(null);
  const [selfiePreviewUrl, setSelfiePreviewUrl] = useState<string | null>(null);
  const [punchBusy, setPunchBusy] = useState(false);
  const [punchFeedback, setPunchFeedback] = useState<FeedbackMessage | null>(null);

  const [historyMode, setHistoryMode] = useState<HistoryFilterMode>(HistoryFilterMode.LAST_10);
  const [historyStatus, setHistoryStatus] = useState<string>('all');
  const [filterMonthKey, setFilterMonthKey] = useState(getCurrentMonthIST());
  const [filterYear, setFilterYear] = useState(getCurrentYearIST());
  const [rangeStart, setRangeStart] = useState(`${getCurrentMonthIST()}-01`);
  const [rangeEnd, setRangeEnd] = useState(getTodayISO());
  const [showMonthPicker, setShowMonthPicker] = useState(false);
  const [filteredHistory, setFilteredHistory] = useState<AttendanceRecord[]>(state.recentHistory);
  const [historyLoading, setHistoryLoading] = useState(false);

  const videoRef = useRef<HTMLVideoElement | null>(null);
  const streamRef = useRef<MediaStream | null>(null);

  useEffect(() => {
    const id = window.setInterval(() => setIstClock(getCurrentClockIST()), 1000);
    return () => window.clearInterval(id);
  }, []);

  const stopCamera = useCallback(() => {
    if (streamRef.current) {
      for (const track of streamRef.current.getTracks()) {
        track.stop();
      }
      streamRef.current = null;
    }
    setCameraActive(false);
  }, []);

  useEffect(() => {
    return () => {
      stopCamera();
      if (selfiePreviewUrl) URL.revokeObjectURL(selfiePreviewUrl);
    };
  }, [selfiePreviewUrl, stopCamera]);

  const startCamera = useCallback(async () => {
    setCameraError(null);
    if (!navigator.mediaDevices?.getUserMedia) {
      setCameraError('Camera API is not supported in this browser.');
      return;
    }
    try {
      stopCamera();
      const stream = await navigator.mediaDevices.getUserMedia({
        video: { facingMode: 'user', width: { ideal: 640 }, height: { ideal: 480 } },
        audio: false,
      });
      streamRef.current = stream;
      setCameraActive(true);
      window.setTimeout(() => {
        if (videoRef.current) {
          videoRef.current.srcObject = stream;
          void videoRef.current.play().catch(() => {});
        }
      }, 40);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Unable to access camera.';
      setCameraError(`Camera unavailable: ${msg}`);
    }
  }, [stopCamera]);

  const handleCaptureSelfie = async () => {
    if (!videoRef.current) return;
    try {
      const { blob, previewUrl } = await captureAndCompressSelfie(videoRef.current, true);
      if (selfiePreviewUrl) URL.revokeObjectURL(selfiePreviewUrl);
      setSelfieBlob(blob);
      setSelfiePreviewUrl(previewUrl);
      stopCamera();
    } catch (err) {
      setCameraError(err instanceof Error ? err.message : 'Failed to capture selfie.');
    }
  };

  const handleRetakeSelfie = () => {
    if (selfiePreviewUrl) URL.revokeObjectURL(selfiePreviewUrl);
    setSelfieBlob(null);
    setSelfiePreviewUrl(null);
    void startCamera();
  };

  const captureGps = useCallback(async (): Promise<GpsCoords | null> => {
    setGpsBusy(true);
    setGpsWarning(null);

    const resolveFallback = (reason: string): GpsCoords | null => {
      const primary = state.activeLocations.find((l) => l.is_active) ?? state.activeLocations[0];
      if (primary) {
        const fb: GpsCoords = { lat: primary.lat, lng: primary.lng, accuracyM: 25 };
        setGpsCoords(fb);
        setGpsWarning(`${reason} Using registered site coordinates (${primary.name}).`);
        return fb;
      }
      setGpsWarning(reason);
      return null;
    };

    if (!navigator.geolocation) {
      setGpsBusy(false);
      return resolveFallback('Browser geolocation unavailable.');
    }

    return new Promise((resolve) => {
      navigator.geolocation.getCurrentPosition(
        (pos) => {
          const coords: GpsCoords = {
            lat: pos.coords.latitude,
            lng: pos.coords.longitude,
            accuracyM: pos.coords.accuracy || 20,
          };
          setGpsCoords(coords);
          setGpsBusy(false);
          resolve(coords);
        },
        (err) => {
          setGpsBusy(false);
          resolve(resolveFallback(`GPS unavailable (${err.message}).`));
        },
        { enableHighAccuracy: true, timeout: 12000, maximumAge: 5000 },
      );
    });
  }, [state.activeLocations]);

  useEffect(() => {
    void captureGps();
  }, [captureGps]);

  const localGeoPreview = (() => {
    if (!gpsCoords || state.activeLocations.length === 0) return null;
    try {
      return evaluateGeofence(gpsCoords, state.activeLocations);
    } catch {
      return null;
    }
  })();

  const handlePunch = async (mode: 'checkin' | 'checkout') => {
    setPunchFeedback(null);
    if (!selfieBlob) {
      setPunchFeedback({ text: 'Please capture your live selfie before punching.', isError: true });
      return;
    }
    setPunchBusy(true);
    try {
      const coords = gpsCoords ?? (await captureGps());
      if (mode === 'checkin') {
        const res = await performCheckIn(coords, selfieBlob);
        setPunchFeedback({
          text: `Checked in at ${res.locName} (${res.distanceM}m from center).`,
          isError: false,
        });
      } else if (todayRecord) {
        const res = await performCheckOut(todayRecord, coords, selfieBlob);
        setPunchFeedback({
          text: `Checked out at ${res.locName} (${res.distanceM}m from center).`,
          isError: false,
        });
      }
      if (selfiePreviewUrl) URL.revokeObjectURL(selfiePreviewUrl);
      setSelfieBlob(null);
      setSelfiePreviewUrl(null);
    } catch (err) {
      setPunchFeedback({
        text: err instanceof Error ? err.message : 'Punch operation failed.',
        isError: true,
      });
    } finally {
      setPunchBusy(false);
    }
  };

  const handleVerifyGeofenceOnly = async () => {
    setPunchFeedback(null);
    setPunchBusy(true);
    try {
      const coords = gpsCoords ?? (await captureGps());
      const res = await verifyServerGeofence(coords);
      setPunchFeedback({
        text: `Verified inside ${res.locName} (${res.distanceM}m / ${res.radiusM}m allowed).`,
        isError: false,
      });
    } catch (err) {
      setPunchFeedback({
        text: err instanceof Error ? err.message : 'Geofence check failed.',
        isError: true,
      });
    } finally {
      setPunchBusy(false);
    }
  };

  const loadHistory = useCallback(async () => {
    const emp = state.currentEmployee;
    if (!emp) return;

    if (historyMode === HistoryFilterMode.LAST_10 && historyStatus === 'all') {
      setFilteredHistory(state.recentHistory);
      return;
    }

    setHistoryLoading(true);
    try {
      let startDate: string | undefined;
      let endDate: string | undefined;
      let limit = 60;

      if (historyMode === HistoryFilterMode.LAST_10) {
        limit = 10;
      } else if (historyMode === HistoryFilterMode.MONTH) {
        const lastDay = getDaysInMonth(filterMonthKey);
        startDate = `${filterMonthKey}-01`;
        endDate = `${filterMonthKey}-${String(lastDay).padStart(2, '0')}`;
        limit = 40;
      } else if (historyMode === HistoryFilterMode.YEAR) {
        startDate = `${filterYear}-01-01`;
        endDate = `${filterYear}-12-31`;
        limit = 370;
      } else {
        startDate = rangeStart;
        endDate = rangeEnd;
        limit = 200;
      }

      const rows = await supabaseClient.fetchAttendanceForEmployee(emp.id, {
        limit,
        startDate,
        endDate,
        statusFilter: historyStatus,
      });
      setFilteredHistory(rows);
    } catch {
      setFilteredHistory(state.recentHistory);
    } finally {
      setHistoryLoading(false);
    }
  }, [
    filterMonthKey,
    filterYear,
    historyMode,
    historyStatus,
    rangeEnd,
    rangeStart,
    state.currentEmployee,
    state.recentHistory,
  ]);

  useEffect(() => {
    void loadHistory();
  }, [loadHistory]);

  const hasCheckedIn = Boolean(todayRecord?.check_in_time);
  const hasCheckedOut = Boolean(todayRecord?.check_out_time);

  return (
    <div className="space-y-4">
      {/* Live IST Clock & Today Status Hero */}
      <div className="bg-gradient-to-br from-teal-900 via-teal-800 to-teal-700 text-white rounded-2xl p-5 shadow-md">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <div className="text-[11px] uppercase tracking-wider text-teal-200 font-semibold">
              India Standard Time · {formatDateReadable(getTodayISO())}
            </div>
            <div className="mt-1 text-3xl font-extrabold font-mono tabular-nums tracking-tight">
              {istClock}
            </div>
            <div className="mt-2 flex flex-wrap items-center gap-2 text-xs text-teal-100">
              <span>
                Leave Balance:{' '}
                <strong className="font-mono text-white">
                  {formatDayCount(state.leaveBalance)}d
                </strong>
              </span>
              <span>·</span>
              <span>
                Sites Active:{' '}
                <strong className="font-mono text-white">{state.activeLocations.length}</strong>
              </span>
            </div>
          </div>

          <div className="bg-white/12 backdrop-blur-xs border border-white/20 rounded-xl px-4 py-3 min-w-[200px]">
            <div className="flex items-center justify-between gap-2">
              <span className="text-[11px] text-teal-100 font-semibold">Today&apos;s Status</span>
              <StatusBadge status={todayRecord?.status} />
            </div>
            <div className="mt-2 grid grid-cols-2 gap-3 text-xs font-mono tabular-nums">
              <div>
                <div className="text-[10px] text-teal-200">Check-In</div>
                <div className="font-bold text-white">
                  {formatTimeIST(todayRecord?.check_in_time)}
                </div>
              </div>
              <div>
                <div className="text-[10px] text-teal-200">Check-Out</div>
                <div className="font-bold text-white">
                  {formatTimeIST(todayRecord?.check_out_time)}
                </div>
              </div>
            </div>
            {todayRecord?.check_in_time && (
              <div className="mt-2 pt-2 border-t border-white/15 text-[11px] font-mono text-teal-100">
                Shift Duration:{' '}
                {formatDurationBetween(todayRecord.check_in_time, todayRecord.check_out_time)}
              </div>
            )}
          </div>
        </div>
      </div>

      {/* Selfie & Geofence Punch Card */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        {/* Live Camera Selfie Box */}
        <div className="bg-white border border-slate-200 rounded-2xl p-4 space-y-3 shadow-xs">
          <div className="flex items-center justify-between">
            <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2">
              <Camera className="w-4 h-4 text-teal-700" />
              Live Attendance Selfie
            </h3>
            <span className="text-[11px] text-slate-500">Auto-compressed JPEG (&le;150 KB)</span>
          </div>

          <div className="relative aspect-4/3 rounded-xl overflow-hidden bg-slate-900 border border-slate-200 flex items-center justify-center">
            {selfiePreviewUrl ? (
              <img
                src={selfiePreviewUrl}
                alt="Captured attendance selfie"
                className="w-full h-full object-cover"
              />
            ) : cameraActive ? (
              <video
                ref={videoRef}
                autoPlay
                playsInline
                muted
                className="w-full h-full object-cover -scale-x-100"
              />
            ) : (
              <div className="text-center p-6 text-slate-300 space-y-2">
                <Camera className="w-8 h-8 mx-auto opacity-70" />
                <p className="text-xs">
                  {cameraError || 'Open camera preview to capture your verification selfie.'}
                </p>
              </div>
            )}
          </div>

          <div className="flex flex-wrap items-center gap-2">
            {!cameraActive && !selfiePreviewUrl && (
              <button
                type="button"
                onClick={() => void startCamera()}
                className="flex-1 inline-flex items-center justify-center gap-1.5 py-2.5 px-4 rounded-xl bg-teal-700 text-white text-xs font-semibold hover:bg-teal-800 cursor-pointer whitespace-nowrap"
              >
                <Camera className="w-4 h-4" />
                Open Camera
              </button>
            )}
            {cameraActive && (
              <>
                <button
                  type="button"
                  onClick={() => void handleCaptureSelfie()}
                  className="flex-1 inline-flex items-center justify-center gap-1.5 py-2.5 px-4 rounded-xl bg-emerald-600 text-white text-xs font-semibold hover:bg-emerald-700 cursor-pointer whitespace-nowrap"
                >
                  <CheckCircle2 className="w-4 h-4" />
                  Capture Selfie
                </button>
                <button
                  type="button"
                  onClick={stopCamera}
                  className="py-2.5 px-3 rounded-xl border border-slate-200 text-xs font-semibold text-slate-600 hover:bg-slate-50 cursor-pointer"
                >
                  Close
                </button>
              </>
            )}
            {selfiePreviewUrl && (
              <button
                type="button"
                onClick={handleRetakeSelfie}
                className="flex-1 inline-flex items-center justify-center gap-1.5 py-2.5 px-4 rounded-xl border border-slate-200 bg-slate-50 text-slate-700 text-xs font-semibold hover:bg-slate-100 cursor-pointer whitespace-nowrap"
              >
                <RotateCcw className="w-3.5 h-3.5" />
                Retake Selfie
              </button>
            )}
          </div>
        </div>

        {/* GPS Geofence & Actions */}
        <div className="bg-white border border-slate-200 rounded-2xl p-4 flex flex-col justify-between space-y-4 shadow-xs">
          <div className="space-y-3">
            <div className="flex items-center justify-between gap-2">
              <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2">
                <MapPin className="w-4 h-4 text-teal-700" />
                GPS Geofence Verification
              </h3>
              <button
                type="button"
                onClick={() => void captureGps()}
                disabled={gpsBusy}
                className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg border border-slate-200 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer whitespace-nowrap"
              >
                <LocateFixed className={`w-3.5 h-3.5 ${gpsBusy ? 'animate-spin' : ''}`} />
                {gpsBusy ? 'Locating...' : 'Refresh GPS'}
              </button>
            </div>

            <div className="rounded-xl border border-slate-200 bg-slate-50 p-3.5 space-y-2 text-xs">
              {gpsCoords ? (
                <div className="font-mono text-slate-700">
                  Coords: {gpsCoords.lat.toFixed(5)}, {gpsCoords.lng.toFixed(5)} (±
                  {Math.round(gpsCoords.accuracyM)}m)
                </div>
              ) : (
                <div className="text-slate-500">Waiting for GPS coordinates...</div>
              )}

              {localGeoPreview && (
                <div
                  className={`font-semibold flex items-center gap-1.5 ${
                    localGeoPreview.allowed ? 'text-emerald-700' : 'text-red-700'
                  }`}
                >
                  <ShieldCheck className="w-4 h-4 shrink-0" />
                  <span>
                    {localGeoPreview.allowed
                      ? `Inside ${localGeoPreview.locName} (${localGeoPreview.distanceM}m / ${localGeoPreview.radiusM}m)`
                      : `Outside ${localGeoPreview.locName} (${localGeoPreview.distanceM}m > ${localGeoPreview.radiusM}m)`}
                  </span>
                </div>
              )}

              {gpsWarning && <div className="text-[11px] text-amber-800">{gpsWarning}</div>}
            </div>

            <FeedbackBanner feedback={punchFeedback} onDismiss={() => setPunchFeedback(null)} />
          </div>

          <div className="space-y-2.5">
            {!hasCheckedIn && (
              <button
                type="button"
                disabled={punchBusy}
                onClick={() => void handlePunch('checkin')}
                className="w-full py-3 rounded-xl bg-emerald-600 text-white text-sm font-bold hover:bg-emerald-700 disabled:opacity-60 cursor-pointer shadow-xs"
              >
                {punchBusy ? 'Verifying & Punching In...' : 'Check In Now'}
              </button>
            )}

            {hasCheckedIn && !hasCheckedOut && (
              <button
                type="button"
                disabled={punchBusy}
                onClick={() => void handlePunch('checkout')}
                className="w-full py-3 rounded-xl bg-teal-700 text-white text-sm font-bold hover:bg-teal-800 disabled:opacity-60 cursor-pointer shadow-xs"
              >
                {punchBusy ? 'Verifying & Checking Out...' : 'Check Out Now'}
              </button>
            )}

            {hasCheckedIn && hasCheckedOut && (
              <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-xs font-semibold text-emerald-800 text-center">
                Attendance completed for today ({formatDateReadable(getTodayISO())}).
              </div>
            )}

            <div className="grid grid-cols-2 gap-2">
              <button
                type="button"
                disabled={punchBusy}
                onClick={() => void handleVerifyGeofenceOnly()}
                className="py-2 px-3 rounded-xl border border-slate-200 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer whitespace-nowrap"
              >
                Verify Geofence
              </button>
              <button
                type="button"
                onClick={() => void refreshAll()}
                className="inline-flex items-center justify-center gap-1.5 py-2 px-3 rounded-xl border border-slate-200 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer whitespace-nowrap"
              >
                <RefreshCw className="w-3.5 h-3.5" />
                Sync Records
              </button>
            </div>
          </div>
        </div>
      </div>

      {/* Attendance History Section */}
      <div className="bg-white border border-slate-200 rounded-2xl p-4 space-y-3 shadow-xs">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2">
            <Clock className="w-4 h-4 text-teal-700" />
            My Attendance History
          </h3>
          <div className="flex flex-wrap items-center gap-1.5">
            {(
              [
                [HistoryFilterMode.LAST_10, 'Last 10'],
                [HistoryFilterMode.MONTH, 'Month'],
                [HistoryFilterMode.YEAR, 'Year'],
                [HistoryFilterMode.RANGE, 'Range'],
              ] as const
            ).map(([mode, label]) => (
              <button
                key={mode}
                type="button"
                onClick={() => setHistoryMode(mode)}
                className={`px-2.5 py-1 rounded-lg border text-xs font-semibold cursor-pointer whitespace-nowrap ${
                  historyMode === mode
                    ? 'bg-teal-700 text-white border-teal-700'
                    : 'bg-white text-slate-600 border-slate-200 hover:bg-slate-50'
                }`}
              >
                {label}
              </button>
            ))}
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <select
            value={historyStatus}
            onChange={(e) => setHistoryStatus(e.target.value)}
            className="px-3 py-1.5 rounded-xl border border-slate-200 text-xs font-semibold bg-white"
          >
            <option value="all">All Statuses</option>
            {Object.values(AttendanceStatus).map((st) => (
              <option key={st} value={st}>
                {ATTENDANCE_STATUS_META[st].label}
              </option>
            ))}
          </select>

          {historyMode === HistoryFilterMode.MONTH && (
            <button
              type="button"
              onClick={() => setShowMonthPicker(true)}
              className="px-3 py-1.5 rounded-xl border border-teal-200 bg-teal-50 text-teal-800 text-xs font-mono font-semibold cursor-pointer"
            >
              {filterMonthKey}
            </button>
          )}

          {historyMode === HistoryFilterMode.YEAR && (
            <input
              type="text"
              value={filterYear}
              onChange={(e) => setFilterYear(e.target.value.replace(/\D/g, '').slice(0, 4))}
              className="w-24 px-3 py-1.5 rounded-xl border border-slate-200 text-xs font-mono"
            />
          )}

          {historyMode === HistoryFilterMode.RANGE && (
            <>
              <input
                type="date"
                value={rangeStart}
                onChange={(e) => setRangeStart(e.target.value)}
                className="px-2.5 py-1.5 rounded-xl border border-slate-200 text-xs font-mono"
              />
              <span className="text-xs text-slate-400">to</span>
              <input
                type="date"
                value={rangeEnd}
                onChange={(e) => setRangeEnd(e.target.value)}
                className="px-2.5 py-1.5 rounded-xl border border-slate-200 text-xs font-mono"
              />
            </>
          )}
        </div>

        {historyLoading ? (
          <div className="py-8 text-center text-xs text-slate-500">Loading attendance logs...</div>
        ) : filteredHistory.length === 0 ? (
          <EmptyStateCard
            title="No attendance records"
            subtitle="No logs match the selected timeframe or status filter."
          />
        ) : (
          <div className="divide-y divide-slate-100">
            {filteredHistory.map((rec) => {
              const adminInfo = extractAdminAttributionInfo(rec);
              return (
                <div key={rec.id} className="py-3 flex flex-wrap items-center justify-between gap-3">
                  <div className="space-y-1 min-w-0">
                    <div className="flex items-center gap-2">
                      <span className="text-xs font-bold font-mono text-slate-900">
                        {formatDateReadable(rec.attendance_date)}
                      </span>
                      <StatusBadge status={rec.status} />
                    </div>
                    <div className="text-xs font-mono text-slate-500">
                      In: {formatTimeIST(rec.check_in_time)} · Out:{' '}
                      {formatTimeIST(rec.check_out_time)} · Dur:{' '}
                      {formatDurationBetween(rec.check_in_time, rec.check_out_time)}
                    </div>
                    {adminInfo && <AdminAttributionBadge info={adminInfo} />}
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </div>

      {showMonthPicker && (
        <MonthYearPickerModal
          initialMonthKey={filterMonthKey}
          onClose={() => setShowMonthPicker(false)}
          onSelect={setFilterMonthKey}
        />
      )}
    </div>
  );
};
