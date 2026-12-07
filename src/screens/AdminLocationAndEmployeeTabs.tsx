import React, { useState } from 'react';
import { Edit3, LocateFixed, MapPin, Plus, Trash2, UserCheck, Users } from 'lucide-react';
import { FeedbackBanner } from '../components/CommonComponents';
import { useApp } from '../context/AppContext';
import { supabaseClient } from '../services/supabaseClient';
import {
  UserRole,
  type Employee,
  type FeedbackMessage,
  type WorkLocation,
} from '../types/attendance';

export const AdminLocationTab: React.FC = () => {
  const { state, loadCalendarAndLocations, removeWorkLocationLocally } = useApp();
  const [editId, setEditId] = useState<string | null>(null);
  const [name, setName] = useState('');
  const [lat, setLat] = useState('');
  const [lng, setLng] = useState('');
  const [radiusM, setRadiusM] = useState('150');
  const [isActive, setIsActive] = useState(true);
  const [busy, setBusy] = useState(false);
  const [feedback, setFeedback] = useState<FeedbackMessage | null>(null);

  const resetForm = () => {
    setEditId(null);
    setName('');
    setLat('');
    setLng('');
    setRadiusM('150');
    setIsActive(true);
  };

  const handleLoadEdit = (loc: WorkLocation) => {
    setEditId(loc.id ?? null);
    setName(loc.name);
    setLat(String(loc.lat));
    setLng(String(loc.lng));
    setRadiusM(String(Math.round(loc.radius_m)));
    setIsActive(loc.is_active);
    setFeedback(null);
  };

  const handleCaptureBrowserGps = () => {
    if (!navigator.geolocation) {
      setFeedback({ text: 'Geolocation unavailable in this browser.', isError: true });
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        setLat(pos.coords.latitude.toFixed(6));
        setLng(pos.coords.longitude.toFixed(6));
        setFeedback({
          text: `Captured current coordinates (±${Math.round(pos.coords.accuracy)}m).`,
          isError: false,
        });
      },
      (err) => {
        setFeedback({ text: `GPS error: ${err.message}`, isError: true });
      },
      { enableHighAccuracy: true, timeout: 10000 },
    );
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    const parsedLat = Number.parseFloat(lat);
    const parsedLng = Number.parseFloat(lng);
    const parsedRadius = Number.parseInt(radiusM, 10);
    if (!name.trim() || !Number.isFinite(parsedLat) || !Number.isFinite(parsedLng) || !parsedRadius) {
      setFeedback({ text: 'Enter valid location name, latitude, longitude, and radius.', isError: true });
      return;
    }
    setBusy(true);
    setFeedback(null);
    try {
      await supabaseClient.saveWorkLocation({
        editId,
        name: name.trim(),
        lat: parsedLat,
        lng: parsedLng,
        radiusM: parsedRadius,
        isActive,
      });
      await loadCalendarAndLocations();
      setFeedback({
        text: editId ? 'Work location updated.' : 'Work location added.',
        isError: false,
      });
      resetForm();
    } catch (err) {
      setFeedback({
        text: err instanceof Error ? err.message : 'Failed to save work location.',
        isError: true,
      });
    } finally {
      setBusy(false);
    }
  };

  const handleDelete = async (loc: WorkLocation) => {
    if (!loc.id) return;
    setBusy(true);
    try {
      await supabaseClient.deleteWorkLocation(loc.id);
      removeWorkLocationLocally(loc.id);
      setFeedback({ text: `Deleted location ${loc.name}.`, isError: false });
      if (editId === loc.id) resetForm();
    } catch (err) {
      setFeedback({
        text: err instanceof Error ? err.message : 'Failed to delete work location.',
        isError: true,
      });
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="space-y-4">
      <form
        onSubmit={(e) => void handleSave(e)}
        className="bg-white border border-slate-200 rounded-2xl p-4 space-y-3 shadow-xs"
      >
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2">
            <MapPin className="w-4 h-4 text-teal-700" />
            {editId ? 'Edit Work Location' : 'Add Work Location Geofence'}
          </h3>
          <button
            type="button"
            onClick={handleCaptureBrowserGps}
            className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg border border-teal-200 bg-teal-50 text-teal-800 text-xs font-semibold hover:bg-teal-100 cursor-pointer"
          >
            <LocateFixed className="w-3.5 h-3.5" />
            Use Current GPS
          </button>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <div>
            <label className="block text-[11px] font-semibold text-slate-600 mb-1">Site Name</label>
            <input
              type="text"
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="Contai Marine Office"
              className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs"
            />
          </div>
          <div>
            <label className="block text-[11px] font-semibold text-slate-600 mb-1">
              Geofence Radius (meters)
            </label>
            <input
              type="number"
              value={radiusM}
              onChange={(e) => setRadiusM(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs font-mono"
            />
          </div>
          <div>
            <label className="block text-[11px] font-semibold text-slate-600 mb-1">Latitude</label>
            <input
              type="text"
              value={lat}
              onChange={(e) => setLat(e.target.value)}
              placeholder="21.7785"
              className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs font-mono"
            />
          </div>
          <div>
            <label className="block text-[11px] font-semibold text-slate-600 mb-1">Longitude</label>
            <input
              type="text"
              value={lng}
              onChange={(e) => setLng(e.target.value)}
              placeholder="87.7495"
              className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs font-mono"
            />
          </div>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-2">
          <label className="inline-flex items-center gap-2 text-xs font-medium text-slate-700 cursor-pointer">
            <input
              type="checkbox"
              checked={isActive}
              onChange={(e) => setIsActive(e.target.checked)}
              className="rounded border-slate-300 text-teal-700"
            />
            Active geofence site
          </label>
          <div className="flex items-center gap-2">
            {editId && (
              <button
                type="button"
                onClick={resetForm}
                className="px-3 py-2 rounded-xl border border-slate-200 text-xs font-semibold text-slate-600 hover:bg-slate-50 cursor-pointer"
              >
                Cancel Edit
              </button>
            )}
            <button
              type="submit"
              disabled={busy}
              className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-teal-700 text-white text-xs font-semibold hover:bg-teal-800 disabled:opacity-60 cursor-pointer"
            >
              <Plus className="w-3.5 h-3.5" />
              {editId ? 'Update Site' : 'Save Site'}
            </button>
          </div>
        </div>

        <FeedbackBanner feedback={feedback} />
      </form>

      <div className="space-y-2">
        {state.allLocations.map((loc) => (
          <div
            key={loc.id || loc.name}
            className="bg-white border border-slate-200 rounded-2xl p-3.5 flex flex-wrap items-center justify-between gap-3"
          >
            <div>
              <div className="flex items-center gap-2">
                <span className="text-sm font-bold text-slate-900">{loc.name}</span>
                <span
                  className={`text-[10px] font-bold px-2 py-0.5 rounded ${
                    loc.is_active
                      ? 'bg-emerald-50 text-emerald-700'
                      : 'bg-slate-100 text-slate-500'
                  }`}
                >
                  {loc.is_active ? 'Active' : 'Inactive'}
                </span>
              </div>
              <div className="text-xs font-mono text-slate-500 mt-0.5">
                {loc.lat.toFixed(5)}, {loc.lng.toFixed(5)} · Radius {Math.round(loc.radius_m)}m
              </div>
            </div>
            <div className="flex items-center gap-1.5">
              <button
                type="button"
                onClick={() => handleLoadEdit(loc)}
                className="p-2 rounded-lg border border-slate-200 text-slate-600 hover:bg-teal-50 hover:text-teal-700 cursor-pointer"
              >
                <Edit3 className="w-3.5 h-3.5" />
              </button>
              <button
                type="button"
                onClick={() => void handleDelete(loc)}
                className="p-2 rounded-lg border border-slate-200 text-slate-600 hover:bg-red-50 hover:text-red-700 cursor-pointer"
              >
                <Trash2 className="w-3.5 h-3.5" />
              </button>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
};

export const AdminEmployeeTab: React.FC = () => {
  const { state, refreshAll } = useApp();
  const [editId, setEditId] = useState<string | null>(null);
  const [employeeCode, setEmployeeCode] = useState('');
  const [fullName, setFullName] = useState('');
  const [role, setRole] = useState<string>(UserRole.EMPLOYEE);
  const [joiningDate, setJoiningDate] = useState('');
  const [authUserId, setAuthUserId] = useState('');
  const [isActive, setIsActive] = useState(true);
  const [reason, setReason] = useState('Staff profile update');
  const [busy, setBusy] = useState(false);
  const [feedback, setFeedback] = useState<FeedbackMessage | null>(null);

  const resetForm = () => {
    setEditId(null);
    setEmployeeCode('');
    setFullName('');
    setRole(UserRole.EMPLOYEE);
    setJoiningDate('');
    setAuthUserId('');
    setIsActive(true);
    setReason('Staff profile update');
  };

  const handleEdit = (emp: Employee) => {
    setEditId(emp.id);
    setEmployeeCode(emp.employee_code);
    setFullName(emp.full_name);
    setRole(emp.role);
    setJoiningDate(emp.joining_date || '');
    setAuthUserId(emp.auth_user_id || '');
    setIsActive(emp.is_active);
    setFeedback(null);
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!employeeCode.trim() || !fullName.trim() || !reason.trim()) {
      setFeedback({ text: 'Employee code, full name, and reason are required.', isError: true });
      return;
    }
    setBusy(true);
    setFeedback(null);
    try {
      await supabaseClient.adminUpsertEmployee({
        id: editId,
        employeeCode: employeeCode.trim(),
        fullName: fullName.trim(),
        role,
        joiningDate: joiningDate.trim() || null,
        authUserId: authUserId.trim() || null,
        isActive,
        reason: reason.trim(),
      });
      await refreshAll();
      setFeedback({
        text: editId ? 'Employee profile updated.' : 'New employee created.',
        isError: false,
      });
      resetForm();
    } catch (err) {
      setFeedback({
        text: err instanceof Error ? err.message : 'Failed to save employee.',
        isError: true,
      });
    } finally {
      setBusy(false);
    }
  };

  const handleDelete = async (emp: Employee) => {
    setBusy(true);
    try {
      await supabaseClient.adminDeleteEmployee(emp.id, 'Removed by admin');
      await refreshAll();
      setFeedback({ text: `Removed ${emp.full_name}.`, isError: false });
      if (editId === emp.id) resetForm();
    } catch (err) {
      setFeedback({
        text: err instanceof Error ? err.message : 'Failed to remove employee.',
        isError: true,
      });
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="space-y-4">
      <form
        onSubmit={(e) => void handleSave(e)}
        className="bg-white border border-slate-200 rounded-2xl p-4 space-y-3 shadow-xs"
      >
        <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2">
          <Users className="w-4 h-4 text-teal-700" />
          {editId ? 'Edit Staff Member' : 'Add / Link Staff Member'}
        </h3>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <div>
            <label className="block text-[11px] font-semibold text-slate-600 mb-1">
              Employee Code
            </label>
            <input
              type="text"
              value={employeeCode}
              onChange={(e) => setEmployeeCode(e.target.value)}
              placeholder="CM-101"
              className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs font-mono"
            />
          </div>
          <div>
            <label className="block text-[11px] font-semibold text-slate-600 mb-1">
              Full Name
            </label>
            <input
              type="text"
              value={fullName}
              onChange={(e) => setFullName(e.target.value)}
              placeholder="Staff full name"
              className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs"
            />
          </div>
          <div>
            <label className="block text-[11px] font-semibold text-slate-600 mb-1">Role</label>
            <select
              value={role}
              onChange={(e) => setRole(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs"
            >
              <option value={UserRole.EMPLOYEE}>Employee</option>
              <option value={UserRole.ADMIN}>Admin</option>
              <option value={UserRole.SUPER_ADMIN}>Super Admin</option>
            </select>
          </div>
          <div>
            <label className="block text-[11px] font-semibold text-slate-600 mb-1">
              Joining Date
            </label>
            <input
              type="date"
              value={joiningDate}
              onChange={(e) => setJoiningDate(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs font-mono"
            />
          </div>
          <div className="sm:col-span-2">
            <label className="block text-[11px] font-semibold text-slate-600 mb-1">
              Supabase Auth User UUID (optional)
            </label>
            <input
              type="text"
              value={authUserId}
              onChange={(e) => setAuthUserId(e.target.value)}
              placeholder="xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx"
              className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs font-mono"
            />
          </div>
          <div className="sm:col-span-2">
            <label className="block text-[11px] font-semibold text-slate-600 mb-1">
              Audit Reason
            </label>
            <input
              type="text"
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs"
            />
          </div>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-2">
          <label className="inline-flex items-center gap-2 text-xs font-medium text-slate-700 cursor-pointer">
            <input
              type="checkbox"
              checked={isActive}
              onChange={(e) => setIsActive(e.target.checked)}
              className="rounded border-slate-300 text-teal-700"
            />
            Active employee account
          </label>
          <div className="flex items-center gap-2">
            {editId && (
              <button
                type="button"
                onClick={resetForm}
                className="px-3 py-2 rounded-xl border border-slate-200 text-xs font-semibold text-slate-600 cursor-pointer"
              >
                Cancel
              </button>
            )}
            <button
              type="submit"
              disabled={busy}
              className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-teal-700 text-white text-xs font-semibold hover:bg-teal-800 disabled:opacity-60 cursor-pointer"
            >
              <UserCheck className="w-3.5 h-3.5" />
              {editId ? 'Update Employee' : 'Save Employee'}
            </button>
          </div>
        </div>

        <FeedbackBanner feedback={feedback} />
      </form>

      <div className="space-y-2">
        {state.allEmployees.map((emp) => (
          <div
            key={emp.id}
            className="bg-white border border-slate-200 rounded-2xl p-3.5 flex flex-wrap items-center justify-between gap-3"
          >
            <div>
              <div className="flex items-center gap-2">
                <span className="text-sm font-bold text-slate-900">{emp.full_name}</span>
                <span className="text-[11px] font-mono text-slate-500">{emp.employee_code}</span>
                <span className="text-[10px] font-bold px-2 py-0.5 rounded bg-teal-50 text-teal-800 uppercase">
                  {emp.role.replace('_', ' ')}
                </span>
                {!emp.is_active && (
                  <span className="text-[10px] font-bold px-2 py-0.5 rounded bg-red-50 text-red-700">
                    Inactive
                  </span>
                )}
              </div>
              {emp.joining_date && (
                <div className="text-[11px] font-mono text-slate-500 mt-0.5">
                  Joined: {emp.joining_date}
                </div>
              )}
            </div>
            <div className="flex items-center gap-1.5">
              <button
                type="button"
                onClick={() => handleEdit(emp)}
                className="p-2 rounded-lg border border-slate-200 text-slate-600 hover:bg-teal-50 hover:text-teal-700 cursor-pointer"
              >
                <Edit3 className="w-3.5 h-3.5" />
              </button>
              <button
                type="button"
                onClick={() => void handleDelete(emp)}
                className="p-2 rounded-lg border border-slate-200 text-slate-600 hover:bg-red-50 hover:text-red-700 cursor-pointer"
              >
                <Trash2 className="w-3.5 h-3.5" />
              </button>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
};
