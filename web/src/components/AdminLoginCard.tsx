'use client';

import React, { useState } from 'react';
import { Lock, ShieldAlert } from 'lucide-react';
import { fetchApi } from '../lib/api';

interface AdminLoginCardProps {
  onSuccess: (token: string, user: any) => void;
  subtitle?: string;
}

export default function AdminLoginCard({ onSuccess, subtitle }: AdminLoginCardProps) {
  const [phoneNumber, setPhoneNumber] = useState('');
  const [pin, setPin] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleLogin = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    setError(null);
    try {
      const res = await fetchApi('/auth/login/pin', {
        method: 'POST',
        body: JSON.stringify({ phoneNumber: phoneNumber.trim(), pin: pin.trim() }),
      });

      if (!res?.accessToken) {
        throw new Error('Authentication succeeded without an access token.');
      }
      if (res?.user?.role !== 'ADMIN') {
        throw new Error(`Account role is "${res?.user?.role || 'UNKNOWN'}". An ADMIN account is required.`);
      }

      localStorage.setItem('rideledger_token', res.accessToken);
      localStorage.setItem('rideledger_admin_user', JSON.stringify(res.user));
      setPin('');
      onSuccess(res.accessToken, res.user);
    } catch (err: any) {
      setError(err?.message || 'Login failed.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="max-w-md mx-auto mt-10 bg-white rounded-2xl border border-slate-200 shadow-sm p-7 space-y-5">
      <div className="flex items-center space-x-3">
        <div className="w-11 h-11 rounded-xl bg-teal-600 text-white flex items-center justify-center">
          <Lock className="w-5 h-5" />
        </div>
        <div>
          <h2 className="text-xl font-bold text-slate-900">Admin Sign In</h2>
          <p className="text-xs text-slate-500">
            {subtitle || 'Sign in with an ADMIN phone & 6-digit PIN to access the RideLedger Admin Portal.'}
          </p>
        </div>
      </div>

      {error && (
        <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-xs text-rose-700 flex items-start space-x-2">
          <ShieldAlert className="w-4 h-4 shrink-0 mt-0.5" />
          <span>{error}</span>
        </div>
      )}

      <form onSubmit={handleLogin} className="space-y-4">
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Admin Phone Number</label>
          <input
            type="text"
            required
            placeholder="e.g. 0911223344"
            value={phoneNumber}
            onChange={(e) => setPhoneNumber(e.target.value)}
            className="w-full px-3.5 py-2.5 text-sm border border-slate-200 rounded-xl bg-slate-50 focus:outline-none focus:ring-2 focus:ring-teal-500"
          />
        </div>
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">6-Digit Security PIN</label>
          <input
            type="password"
            required
            maxLength={6}
            placeholder="••••••"
            value={pin}
            onChange={(e) => setPin(e.target.value)}
            className="w-full px-3.5 py-2.5 text-sm border border-slate-200 rounded-xl bg-slate-50 focus:outline-none focus:ring-2 focus:ring-teal-500"
          />
        </div>
        <button
          type="submit"
          disabled={loading}
          className="w-full py-2.5 rounded-xl bg-teal-600 hover:bg-teal-500 disabled:opacity-60 text-white font-semibold text-sm transition-colors"
        >
          {loading ? 'Signing In...' : 'Sign In to Admin Portal'}
        </button>
      </form>
    </div>
  );
}
