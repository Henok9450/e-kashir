'use client';

import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
  CheckCircle2,
  LogOut,
  MessageCircle,
  RefreshCw,
  Search,
  Users,
} from 'lucide-react';
import { fetchApi } from '../../lib/api';
import AdminLoginCard from '../../components/AdminLoginCard';

interface DriverRow {
  id: string;
  fullName: string;
  phoneNumber: string;
  driverType?: string;
  accountStatus: string;
  phoneVerified: boolean;
  vehicleModel?: string | null;
  plateNumber?: string | null;
  telegramLinked?: boolean;
  telegramUsername?: string | null;
  telegramDisplay?: string | null;
  subscription: {
    planName: string;
    status: string;
    expiryDate: string;
    daysRemaining: number;
  } | null;
  usage: {
    tripsCount: number;
    routesCount: number;
    telebirrSmsCount: number;
  };
  createdAt: string;
}

const SUB_BADGES: Record<string, string> = {
  ACTIVE: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  TRIAL: 'bg-blue-50 text-blue-700 border-blue-200',
  GRACE_PERIOD: 'bg-amber-50 text-amber-700 border-amber-200',
  EXPIRED: 'bg-rose-50 text-rose-700 border-rose-200',
  NOT_SUBSCRIBED: 'bg-slate-100 text-slate-600 border-slate-200',
};

export default function RegisteredDriversPage() {
  const [token, setToken] = useState<string | null>(null);
  const [adminUser, setAdminUser] = useState<any>(null);
  const [drivers, setDrivers] = useState<DriverRow[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [filter, setFilter] = useState<string>('ALL');
  const [searchQuery, setSearchQuery] = useState('');

  useEffect(() => {
    const savedToken = localStorage.getItem('e-Cashier_token');
    const savedUser = localStorage.getItem('e-Cashier_admin_user');
    if (savedToken) setToken(savedToken);
    if (savedUser) {
      try {
        setAdminUser(JSON.parse(savedUser));
      } catch {
        // ignore
      }
    }
  }, []);

  const loadDrivers = useCallback(async () => {
    if (!token) return;
    setLoading(true);
    setError(null);
    try {
      const res = await fetchApi('/subscriptions/admin/drivers');
      setDrivers(Array.isArray(res) ? res : []);
    } catch (err: any) {
      setError(err?.message || 'Failed to load drivers.');
    } finally {
      setLoading(false);
    }
  }, [token]);

  useEffect(() => {
    if (token) {
      loadDrivers();
    }
  }, [token, loadDrivers]);

  const handleLogout = () => {
    localStorage.removeItem('e-Cashier_token');
    localStorage.removeItem('e-Cashier_admin_user');
    setToken(null);
    setAdminUser(null);
    setDrivers([]);
  };

  const filteredDrivers = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return drivers.filter((d) => {
      const subStatus = d.subscription?.status || 'NOT_SUBSCRIBED';
      if (filter === 'TELEGRAM' && !d.telegramLinked && !d.telegramUsername) return false;
      if (filter !== 'ALL' && filter !== 'TELEGRAM' && subStatus !== filter) return false;
      if (!q) return true;
      const haystack = [
        d.fullName,
        d.phoneNumber,
        d.plateNumber || '',
        d.vehicleModel || '',
        d.telegramUsername || '',
        d.subscription?.planName || '',
      ]
        .join(' ')
        .toLowerCase();
      return haystack.includes(q);
    });
  }, [drivers, filter, searchQuery]);

  if (!token) {
    return (
      <AdminLoginCard
        subtitle="Sign in with an ADMIN account to view registered e-Cashier merchants, cashiers, and subscription statuses."
        onSuccess={(tok, usr) => {
          setToken(tok);
          setAdminUser(usr);
        }}
      />
    );
  }

  return (
    <div className="space-y-6 max-w-7xl mx-auto">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h2 className="text-2xl font-bold text-slate-900 tracking-tight">
            Registered Merchants &amp; Cashiers
          </h2>
          <p className="text-sm text-slate-500">
            Live directory of Android e-Cashier shops, Telegram Bot link status, and subscription plans.
          </p>
        </div>

        <div className="flex items-center space-x-3">
          {adminUser && (
            <span className="text-xs px-3 py-1.5 rounded-lg bg-slate-100 text-slate-700 border border-slate-200 font-medium">
              {adminUser.fullName || adminUser.phoneNumber} ({adminUser.role})
            </span>
          )}
          <button
            onClick={loadDrivers}
            disabled={loading}
            className="px-3.5 py-2 rounded-xl bg-white hover:bg-slate-50 text-slate-700 border border-slate-200 text-xs font-semibold flex items-center space-x-1.5"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
            <span>Refresh</span>
          </button>
          <button
            onClick={handleLogout}
            className="px-3.5 py-2 rounded-xl bg-slate-900 hover:bg-slate-800 text-white text-xs font-semibold flex items-center space-x-1.5"
          >
            <LogOut className="w-3.5 h-3.5" />
            <span>Sign Out</span>
          </button>
        </div>
      </div>

      {error && (
        <div className="p-4 rounded-xl bg-rose-50 border border-rose-200 text-sm text-rose-700">
          {error}
        </div>
      )}

      {/* Filters & Search */}
      <div className="bg-white p-4 rounded-2xl border border-slate-200 shadow-sm flex flex-col md:flex-row md:items-center md:justify-between gap-3">
        <div className="flex flex-wrap gap-2">
          {[
            { key: 'ALL', label: `All (${drivers.length})` },
            { key: 'ACTIVE', label: 'Active' },
            { key: 'TRIAL', label: 'Trial' },
            { key: 'EXPIRED', label: 'Expired' },
            { key: 'TELEGRAM', label: 'Telegram Linked' },
          ].map((tab) => (
            <button
              key={tab.key}
              onClick={() => setFilter(tab.key)}
              className={`px-3 py-1.5 rounded-lg text-xs font-semibold transition-colors ${
                filter === tab.key
                  ? 'bg-teal-600 text-white'
                  : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
              }`}
            >
              {tab.label}
            </button>
          ))}
        </div>

        <div className="relative w-full md:w-72">
          <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            type="text"
            placeholder="Search name, phone, shop, @telegram..."
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            className="w-full pl-9 pr-3 py-2 text-xs bg-slate-50 border border-slate-200 rounded-xl focus:outline-none focus:ring-2 focus:ring-teal-500"
          />
        </div>
      </div>

      {/* Drivers Table */}
      <div className="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse">
            <thead>
              <tr className="bg-slate-50 border-b border-slate-200 text-[11px] font-bold uppercase tracking-wider text-slate-500">
                <th className="py-3.5 px-4">Merchant / Cashier</th>
                <th className="py-3.5 px-4">Business / Category</th>
                <th className="py-3.5 px-4">Telegram Bot</th>
                <th className="py-3.5 px-4">Subscription</th>
                <th className="py-3.5 px-4">App Activity</th>
                <th className="py-3.5 px-4">Registered</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 text-xs">
              {loading && drivers.length === 0 ? (
                <tr>
                  <td colSpan={6} className="py-10 text-center text-slate-400 text-sm">
                    Loading registered drivers...
                  </td>
                </tr>
              ) : filteredDrivers.length === 0 ? (
                <tr>
                  <td colSpan={6} className="py-10 text-center text-slate-400 text-sm">
                    <Users className="w-5 h-5 mx-auto mb-2 text-slate-300" />
                    No merchants or cashiers match your filter.
                  </td>
                </tr>
              ) : (
                filteredDrivers.map((d) => {
                  const status = d.subscription?.status || 'NOT_SUBSCRIBED';
                  const badgeCls = SUB_BADGES[status] || SUB_BADGES.NOT_SUBSCRIBED;
                  return (
                    <tr key={d.id} className="hover:bg-slate-50/70">
                      <td className="py-3.5 px-4">
                        <div className="font-semibold text-slate-900 flex items-center space-x-1">
                          <span>{d.fullName}</span>
                          {d.phoneVerified && <CheckCircle2 className="w-3.5 h-3.5 text-emerald-500" />}
                        </div>
                        <div className="text-slate-500 font-mono">{d.phoneNumber}</div>
                      </td>
                      <td className="py-3.5 px-4">
                        <div className="text-slate-800">
                          {(d.vehicleModel || '').replace(/^Taxi\s+/i, '') || 'General Shop'}
                        </div>
                        <div className="text-slate-400 font-mono">{d.plateNumber || ''}</div>
                      </td>
                      <td className="py-3.5 px-4">
                        {d.telegramLinked || d.telegramUsername ? (
                          <span className="inline-flex items-center space-x-1 px-2 py-0.5 rounded-full bg-teal-50 text-teal-700 border border-teal-200 font-medium">
                            <MessageCircle className="w-3 h-3" />
                            <span>
                              {d.telegramDisplay || (d.telegramUsername ? `@${d.telegramUsername}` : 'Linked')}
                            </span>
                          </span>
                        ) : (
                          <span className="text-slate-400">Not linked</span>
                        )}
                      </td>
                      <td className="py-3.5 px-4">
                        <span className={`inline-flex px-2 py-0.5 rounded-full font-semibold border ${badgeCls}`}>
                          {d.subscription ? `${d.subscription.planName} · ${status}` : 'None'}
                        </span>
                        {d.subscription && (
                          <div className="text-[11px] text-slate-400 mt-0.5">
                            {d.subscription.daysRemaining} days left
                          </div>
                        )}
                      </td>
                      <td className="py-3.5 px-4 text-slate-600">
                        <div>{d.usage.telebirrSmsCount} transactions synced</div>
                        <div className="text-[11px] text-slate-400">
                          Status: {d.accountStatus || 'ACTIVE'}
                        </div>
                      </td>
                      <td className="py-3.5 px-4 text-slate-500">
                        {new Date(d.createdAt).toLocaleDateString()}
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
