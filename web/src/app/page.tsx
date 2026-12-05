'use client';

import React, { useCallback, useEffect, useState } from 'react';
import Link from 'next/link';
import {
  Activity,
  ArrowRight,
  Clock,
  CreditCard,
  FileImage,
  LogOut,
  MapPin,
  MessageCircle,
  RefreshCw,
  Smartphone,
  Users,
  Wallet,
} from 'lucide-react';
import { fetchApi } from '../lib/api';
import AdminLoginCard from '../components/AdminLoginCard';

interface OverviewData {
  drivers: {
    total: number;
    telegramLinked: number;
  };
  subscriptions: {
    trial: number;
    active: number;
    gracePeriod: number;
    expired: number;
    pendingUploadOrders: number;
    underReviewOrders: number;
    verifiedPaymentsCount: number;
    totalRevenueCents: number;
    totalRevenueFormatted: string;
  };
  appUsage: {
    totalTrips: number;
    totalRoutes: number;
    totalTransactions: number;
    totalCashCollections: number;
  };
  expiringSoon: Array<{
    id: string;
    fullName: string;
    phoneNumber: string;
    planName: string;
    status: string;
    expiryDate: string;
    daysRemaining: number;
  }>;
  recentDrivers: Array<{
    id: string;
    fullName: string;
    phoneNumber: string;
    driverType?: string;
    telegramUsername?: string | null;
    planName: string;
    subscriptionStatus: string;
    createdAt: string;
  }>;
}

export default function PlatformOverviewPage() {
  const [token, setToken] = useState<string | null>(null);
  const [adminUser, setAdminUser] = useState<any>(null);
  const [data, setData] = useState<OverviewData | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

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

  const loadOverview = useCallback(async () => {
    if (!token) return;
    setLoading(true);
    setError(null);
    try {
      const res = await fetchApi('/subscriptions/admin/overview');
      setData(res);
    } catch (err: any) {
      setError(err?.message || 'Failed to load platform overview.');
    } finally {
      setLoading(false);
    }
  }, [token]);

  useEffect(() => {
    if (token) {
      loadOverview();
    }
  }, [token, loadOverview]);

  const handleLogout = () => {
    localStorage.removeItem('e-Cashier_token');
    localStorage.removeItem('e-Cashier_admin_user');
    setToken(null);
    setAdminUser(null);
    setData(null);
  };

  if (!token) {
    return (
      <AdminLoginCard
        subtitle="Sign in with an ADMIN account to monitor e-Cashier drivers, subscriptions, and Telebirr approvals."
        onSuccess={(tok, usr) => {
          setToken(tok);
          setAdminUser(usr);
        }}
      />
    );
  }

  return (
    <div className="space-y-6 max-w-7xl mx-auto">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h2 className="text-2xl font-bold text-slate-900 tracking-tight">
            e-ካሸር (e-Cashier) Merchant Portal
          </h2>
          <p className="text-sm text-slate-500">
            SME subscription revenue, Telegram receipt queue, and Android cashier adoption across all shops.
          </p>
        </div>

        <div className="flex items-center space-x-3">
          {adminUser && (
            <span className="text-xs px-3 py-1.5 rounded-lg bg-slate-100 text-slate-700 border border-slate-200 font-medium">
              {adminUser.fullName || adminUser.phoneNumber} ({adminUser.role})
            </span>
          )}
          <button
            onClick={loadOverview}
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
        <div className="p-4 rounded-xl bg-rose-50 border border-rose-200 text-sm text-rose-700 flex items-center justify-between">
          <span>{error}</span>
          <button onClick={loadOverview} className="text-xs font-semibold underline">
            Retry
          </button>
        </div>
      )}

      {/* Action Banner for Pending Telegram Receipts */}
      {data && data.subscriptions.underReviewOrders > 0 && (
        <div className="bg-amber-50 border border-amber-200 rounded-2xl p-4 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
          <div className="flex items-center space-x-3">
            <div className="w-10 h-10 rounded-xl bg-amber-100 text-amber-700 flex items-center justify-center">
              <FileImage className="w-5 h-5" />
            </div>
            <div>
              <div className="text-sm font-bold text-amber-950">
                {data.subscriptions.underReviewOrders} Telegram payment receipt
                {data.subscriptions.underReviewOrders > 1 ? 's' : ''} awaiting verification
              </div>
              <div className="text-xs text-amber-800">
                Review the uploaded bank/mobile money screenshots and activate merchant subscriptions.
              </div>
            </div>
          </div>
          <Link
            href="/subscriptions"
            className="px-4 py-2 rounded-xl bg-amber-600 hover:bg-amber-500 text-white text-xs font-bold inline-flex items-center space-x-1.5 self-start sm:self-auto"
          >
            <span>Review Receipts</span>
            <ArrowRight className="w-3.5 h-3.5" />
          </Link>
        </div>
      )}

      {/* Top SaaS KPIs */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-slate-500">
            <span>SaaS Subscription Revenue</span>
            <Wallet className="w-4 h-4 text-emerald-600" />
          </div>
          <div className="text-2xl font-bold text-slate-900 mt-2">
            {data ? data.subscriptions.totalRevenueFormatted : '—'}
          </div>
          <div className="text-xs text-slate-500 mt-1">
            {data ? `${data.subscriptions.verifiedPaymentsCount} verified payments` : 'Loading...'}
          </div>
        </div>

        <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-slate-500">
            <span>Registered Merchants &amp; Cashiers</span>
            <Users className="w-4 h-4 text-teal-600" />
          </div>
          <div className="text-2xl font-bold text-slate-900 mt-2">
            {data ? data.drivers.total : '—'}
          </div>
          <div className="text-xs text-teal-700 mt-1 flex items-center space-x-1">
            <MessageCircle className="w-3.5 h-3.5" />
            <span>{data ? `${data.drivers.telegramLinked} linked to Telegram Bot` : '...'}</span>
          </div>
        </div>

        <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-slate-500">
            <span>Subscription Breakdown</span>
            <CreditCard className="w-4 h-4 text-blue-600" />
          </div>
          <div className="text-2xl font-bold text-slate-900 mt-2">
            {data ? `${data.subscriptions.active} Active` : '—'}
          </div>
          <div className="text-xs text-slate-500 mt-1">
            {data
              ? `${data.subscriptions.trial} Trial · ${data.subscriptions.gracePeriod} Grace · ${data.subscriptions.expired} Expired`
              : 'Loading...'}
          </div>
        </div>

        <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-slate-500">
            <span>Receipt Approval Queue</span>
            <FileImage className="w-4 h-4 text-amber-600" />
          </div>
          <div className="text-2xl font-bold text-slate-900 mt-2">
            {data ? data.subscriptions.underReviewOrders : '—'}
          </div>
          <div className="text-xs text-slate-500 mt-1">
            {data ? `${data.subscriptions.pendingUploadOrders} awaiting Telegram photo` : 'Loading...'}
          </div>
        </div>
      </div>

      {/* Android App Usage Pulse */}
      <div className="bg-white p-6 rounded-2xl border border-slate-200 shadow-sm space-y-4">
        <div className="flex items-center justify-between">
          <div>
            <h3 className="text-base font-bold text-slate-900">Android App Adoption &amp; Sync Pulse</h3>
            <p className="text-xs text-slate-500">
              Aggregated activity synced from drivers&apos; e-Cashier Android apps (health indicator for sync &amp; SMS parsing).
            </p>
          </div>
          <Activity className="w-5 h-5 text-teal-600" />
        </div>

        <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
          <div className="p-4 rounded-xl bg-slate-50 border border-slate-100">
            <div className="text-xs text-slate-500 flex items-center space-x-1.5">
              <Smartphone className="w-3.5 h-3.5 text-slate-400" />
              <span>Synced Trips</span>
            </div>
            <div className="text-xl font-bold text-slate-900 mt-1">
              {data ? data.appUsage.totalTrips : '—'}
            </div>
          </div>
          <div className="p-4 rounded-xl bg-slate-50 border border-slate-100">
            <div className="text-xs text-slate-500 flex items-center space-x-1.5">
              <MapPin className="w-3.5 h-3.5 text-slate-400" />
              <span>Saved Routes</span>
            </div>
            <div className="text-xl font-bold text-slate-900 mt-1">
              {data ? data.appUsage.totalRoutes : '—'}
            </div>
          </div>
          <div className="p-4 rounded-xl bg-emerald-50/60 border border-emerald-100">
            <div className="text-xs text-emerald-700 font-medium">Telebirr SMS Parsed</div>
            <div className="text-xl font-bold text-emerald-900 mt-1">
              {data ? data.appUsage.totalTransactions : '—'}
            </div>
          </div>
          <div className="p-4 rounded-xl bg-blue-50/60 border border-blue-100">
            <div className="text-xs text-blue-700 font-medium">Physical Cash Logs</div>
            <div className="text-xl font-bold text-blue-900 mt-1">
              {data ? data.appUsage.totalCashCollections : '—'}
            </div>
          </div>
        </div>
      </div>

      {/* Bottom 2-Column: Expiring Soon & Recent Registrations */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="bg-white p-6 rounded-2xl border border-slate-200 shadow-sm space-y-4">
          <div className="flex items-center justify-between">
            <h3 className="text-base font-bold text-slate-900 flex items-center space-x-2">
              <Clock className="w-4 h-4 text-amber-600" />
              <span>Trials / Plans Expiring Within 5 Days</span>
            </h3>
            <Link href="/drivers" className="text-xs font-semibold text-teal-600 hover:underline">
              View All Drivers
            </Link>
          </div>

          {!data || data.expiringSoon.length === 0 ? (
            <div className="text-xs text-slate-400 py-6 text-center">
              No driver subscriptions expiring in the next 5 days.
            </div>
          ) : (
            <div className="divide-y divide-slate-100">
              {data.expiringSoon.map((d) => (
                <div key={d.id} className="py-3 flex items-center justify-between text-xs">
                  <div>
                    <div className="font-semibold text-slate-900">{d.fullName}</div>
                    <div className="text-slate-500 font-mono">{d.phoneNumber}</div>
                  </div>
                  <div className="text-right">
                    <div className="font-semibold text-amber-700">{d.daysRemaining} days left</div>
                    <div className="text-slate-400">
                      {d.planName} ({d.status})
                    </div>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>

        <div className="bg-white p-6 rounded-2xl border border-slate-200 shadow-sm space-y-4">
          <div className="flex items-center justify-between">
            <h3 className="text-base font-bold text-slate-900 flex items-center space-x-2">
              <Users className="w-4 h-4 text-teal-600" />
              <span>Recent Driver Registrations</span>
            </h3>
            <Link href="/drivers" className="text-xs font-semibold text-teal-600 hover:underline">
              Directory
            </Link>
          </div>

          {!data || data.recentDrivers.length === 0 ? (
            <div className="text-xs text-slate-400 py-6 text-center">No registered drivers yet.</div>
          ) : (
            <div className="divide-y divide-slate-100">
              {data.recentDrivers.map((d) => (
                <div key={d.id} className="py-3 flex items-center justify-between text-xs">
                  <div>
                    <div className="font-semibold text-slate-900">{d.fullName}</div>
                    <div className="text-slate-500 font-mono">
                      {d.phoneNumber}
                      {d.telegramUsername ? ` · @${d.telegramUsername}` : ''}
                    </div>
                  </div>
                  <div className="text-right">
                    <span className="px-2 py-0.5 rounded-full bg-slate-100 text-slate-700 font-semibold">
                      {d.planName} ({d.subscriptionStatus})
                    </span>
                    <div className="text-[11px] text-slate-400 mt-1">
                      {new Date(d.createdAt).toLocaleDateString()}
                    </div>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
