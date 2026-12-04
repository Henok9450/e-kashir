'use client';

import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
  CheckCircle2,
  Clock,
  CreditCard,
  Eye,
  FileImage,
  Lock,
  LogOut,
  RefreshCw,
  Search,
  ShieldAlert,
  X,
  XCircle,
} from 'lucide-react';
import { fetchApi, fetchBlobUrl } from '../../lib/api';

interface EvidenceItem {
  id: string;
  fileSizeBytes: number;
  fileMimeType: string;
  uploadedAt: string;
}

interface AdminPaymentOrder {
  id: string;
  orderReference: string;
  customer: {
    userId: string;
    fullName: string;
    phoneNumber: string;
  };
  plan: {
    id: string;
    name: string;
    durationDays: number;
  };
  amountCents: number;
  amountFormatted: string;
  paymentMethod: string;
  status: string;
  customerNotes?: string;
  adminNotes?: string;
  rejectionReason?: string;
  providerReference?: string;
  reviewedBy?: string;
  reviewedAt?: string;
  evidences: EvidenceItem[];
  createdAt: string;
}

const STATUS_BADGES: Record<string, { label: string; cls: string }> = {
  UNDER_REVIEW: {
    label: 'Under Review',
    cls: 'bg-amber-50 text-amber-700 border-amber-200',
  },
  PENDING_EVIDENCE: {
    label: 'Awaiting Receipt',
    cls: 'bg-slate-100 text-slate-700 border-slate-200',
  },
  VERIFIED: {
    label: 'Approved',
    cls: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  },
  REJECTED: {
    label: 'Rejected',
    cls: 'bg-rose-50 text-rose-700 border-rose-200',
  },
  EXPIRED: {
    label: 'Expired',
    cls: 'bg-slate-100 text-slate-500 border-slate-200',
  },
  CANCELLED: {
    label: 'Cancelled',
    cls: 'bg-slate-100 text-slate-500 border-slate-200',
  },
};

export default function SubscriptionsAdminPage() {
  const [token, setToken] = useState<string | null>(null);
  const [adminUser, setAdminUser] = useState<{ fullName?: string; phoneNumber?: string; role?: string } | null>(null);

  // Login form state
  const [phoneNumber, setPhoneNumber] = useState('');
  const [pin, setPin] = useState('');
  const [authLoading, setAuthLoading] = useState(false);
  const [authError, setAuthError] = useState<string | null>(null);

  // Orders state
  const [orders, setOrders] = useState<AdminPaymentOrder[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [statusFilter, setStatusFilter] = useState<string>('ALL');
  const [searchQuery, setSearchQuery] = useState('');

  // Modal / review state
  const [selectedOrder, setSelectedOrder] = useState<AdminPaymentOrder | null>(null);
  const [selectedEvidenceIdx, setSelectedEvidenceIdx] = useState(0);
  const [evidenceUrl, setEvidenceUrl] = useState<string | null>(null);
  const [evidenceLoading, setEvidenceLoading] = useState(false);
  const [evidenceError, setEvidenceError] = useState<string | null>(null);

  // Approve / Reject form state
  const [txRef, setTxRef] = useState('');
  const [verifiedAmountEtb, setVerifiedAmountEtb] = useState('');
  const [adminNotes, setAdminNotes] = useState('');
  const [rejectionReason, setRejectionReason] = useState('');
  const [actionLoading, setActionLoading] = useState(false);
  const [actionMessage, setActionMessage] = useState<{ type: 'success' | 'error'; text: string } | null>(null);

  useEffect(() => {
    const savedToken = localStorage.getItem('rideledger_token');
    const savedUser = localStorage.getItem('rideledger_admin_user');
    if (savedToken) {
      setToken(savedToken);
    }
    if (savedUser) {
      try {
        setAdminUser(JSON.parse(savedUser));
      } catch {
        // ignore invalid json
      }
    }
  }, []);

  const loadOrders = useCallback(async () => {
    if (!token) return;
    setLoading(true);
    setError(null);
    try {
      const data = await fetchApi('/subscriptions/admin/orders');
      setOrders(Array.isArray(data) ? data : []);
    } catch (err: any) {
      setError(err?.message || 'Failed to load payment orders.');
    } finally {
      setLoading(false);
    }
  }, [token]);

  useEffect(() => {
    if (token) {
      loadOrders();
    }
  }, [token, loadOrders]);

  // Load receipt image blob whenever selectedOrder or selectedEvidenceIdx changes
  useEffect(() => {
    let active = true;
    let objectUrl: string | null = null;

    async function loadReceipt() {
      setEvidenceUrl(null);
      setEvidenceError(null);
      if (!selectedOrder || !selectedOrder.evidences || selectedOrder.evidences.length === 0) {
        return;
      }
      const ev = selectedOrder.evidences[selectedEvidenceIdx] || selectedOrder.evidences[0];
      if (!ev) return;

      setEvidenceLoading(true);
      try {
        const url = await fetchBlobUrl(`/subscriptions/admin/orders/${selectedOrder.id}/evidence/${ev.id}`);
        if (!active) {
          URL.revokeObjectURL(url);
          return;
        }
        objectUrl = url;
        setEvidenceUrl(url);
      } catch (err: any) {
        if (active) {
          setEvidenceError(err?.message || 'Unable to load receipt image.');
        }
      } finally {
        if (active) {
          setEvidenceLoading(false);
        }
      }
    }

    loadReceipt();
    return () => {
      active = false;
      if (objectUrl) {
        URL.revokeObjectURL(objectUrl);
      }
    };
  }, [selectedOrder, selectedEvidenceIdx]);

  const handleLogin = async (e: React.FormEvent) => {
    e.preventDefault();
    setAuthLoading(true);
    setAuthError(null);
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
      setToken(res.accessToken);
      setAdminUser(res.user);
      setPin('');
    } catch (err: any) {
      setAuthError(err?.message || 'Login failed.');
    } finally {
      setAuthLoading(false);
    }
  };

  const handleLogout = () => {
    localStorage.removeItem('rideledger_token');
    localStorage.removeItem('rideledger_admin_user');
    setToken(null);
    setAdminUser(null);
    setOrders([]);
    setSelectedOrder(null);
  };

  const openOrderModal = (order: AdminPaymentOrder) => {
    setSelectedOrder(order);
    setSelectedEvidenceIdx(0);
    setTxRef(order.providerReference || '');
    setVerifiedAmountEtb((order.amountCents / 100).toFixed(2));
    setAdminNotes(order.adminNotes || '');
    setRejectionReason(order.rejectionReason || '');
    setActionMessage(null);
  };

  const handleApprove = async () => {
    if (!selectedOrder) return;
    if (!txRef.trim()) {
      setActionMessage({ type: 'error', text: 'Please enter the Telebirr or bank transaction reference.' });
      return;
    }

    const parsedEtb = Number.parseFloat(verifiedAmountEtb);
    const verifiedAmountCents = Number.isFinite(parsedEtb) && parsedEtb > 0
      ? Math.round(parsedEtb * 100)
      : selectedOrder.amountCents;

    setActionLoading(true);
    setActionMessage(null);
    try {
      const res = await fetchApi(`/subscriptions/admin/orders/${selectedOrder.id}/approve`, {
        method: 'POST',
        body: JSON.stringify({
          transactionReference: txRef.trim(),
          verifiedAmountCents,
          adminNotes: adminNotes.trim() || undefined,
        }),
      });
      setActionMessage({
        type: 'success',
        text: res?.message || 'Order approved and subscription activated.',
      });
      await loadOrders();
      setSelectedOrder(null);
    } catch (err: any) {
      setActionMessage({ type: 'error', text: err?.message || 'Approval failed.' });
    } finally {
      setActionLoading(false);
    }
  };

  const handleReject = async () => {
    if (!selectedOrder) return;
    if (!rejectionReason.trim()) {
      setActionMessage({ type: 'error', text: 'Please provide a rejection reason for the driver.' });
      return;
    }

    setActionLoading(true);
    setActionMessage(null);
    try {
      const res = await fetchApi(`/subscriptions/admin/orders/${selectedOrder.id}/reject`, {
        method: 'POST',
        body: JSON.stringify({
          rejectionReason: rejectionReason.trim(),
          adminNotes: adminNotes.trim() || undefined,
        }),
      });
      setActionMessage({
        type: 'success',
        text: res?.message || 'Order rejected.',
      });
      await loadOrders();
      setSelectedOrder(null);
    } catch (err: any) {
      setActionMessage({ type: 'error', text: err?.message || 'Rejection failed.' });
    } finally {
      setActionLoading(false);
    }
  };

  const counts = useMemo(() => {
    return {
      underReview: orders.filter((o) => o.status === 'UNDER_REVIEW').length,
      pending: orders.filter((o) => o.status === 'PENDING_EVIDENCE').length,
      verified: orders.filter((o) => o.status === 'VERIFIED').length,
      rejected: orders.filter((o) => o.status === 'REJECTED').length,
    };
  }, [orders]);

  const filteredOrders = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return orders.filter((o) => {
      if (statusFilter !== 'ALL' && o.status !== statusFilter) return false;
      if (!q) return true;
      const haystack = [
        o.orderReference,
        o.customer?.fullName,
        o.customer?.phoneNumber,
        o.plan?.name,
        o.paymentMethod,
        o.providerReference || '',
      ]
        .join(' ')
        .toLowerCase();
      return haystack.includes(q);
    });
  }, [orders, statusFilter, searchQuery]);

  if (!token) {
    return (
      <div className="max-w-md mx-auto mt-10 bg-white rounded-2xl border border-slate-200 shadow-sm p-7 space-y-5">
        <div className="flex items-center space-x-3">
          <div className="w-11 h-11 rounded-xl bg-teal-600 text-white flex items-center justify-center">
            <Lock className="w-5 h-5" />
          </div>
          <div>
            <h2 className="text-xl font-bold text-slate-900">Admin Sign In</h2>
            <p className="text-xs text-slate-500">
              Sign in with an ADMIN phone &amp; 6-digit PIN to review Telebirr &amp; bank receipts.
            </p>
          </div>
        </div>

        {authError && (
          <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-xs text-rose-700 flex items-start space-x-2">
            <ShieldAlert className="w-4 h-4 shrink-0 mt-0.5" />
            <span>{authError}</span>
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
            disabled={authLoading}
            className="w-full py-2.5 rounded-xl bg-teal-600 hover:bg-teal-500 disabled:opacity-60 text-white font-semibold text-sm transition-colors"
          >
            {authLoading ? 'Signing In...' : 'Sign In to Subscription Approvals'}
          </button>
        </form>
      </div>
    );
  }

  return (
    <div className="space-y-6 max-w-7xl mx-auto">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h2 className="text-2xl font-bold text-slate-900 tracking-tight">
            Subscription Payment Approvals
          </h2>
          <p className="text-sm text-slate-500">
            Verify Telebirr &amp; bank transfer receipts submitted via the RideLedger Telegram bot.
          </p>
        </div>

        <div className="flex items-center space-x-3">
          {adminUser && (
            <span className="text-xs px-3 py-1.5 rounded-lg bg-slate-100 text-slate-700 border border-slate-200 font-medium">
              {adminUser.fullName || adminUser.phoneNumber} ({adminUser.role})
            </span>
          )}
          <button
            onClick={loadOrders}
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

      {/* KPI Summary */}
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="bg-white p-4 rounded-xl border border-amber-200 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-amber-700">
            <span>Under Review (Receipts Ready)</span>
            <FileImage className="w-4 h-4" />
          </div>
          <div className="text-2xl font-bold text-slate-900 mt-2">{counts.underReview}</div>
        </div>
        <div className="bg-white p-4 rounded-xl border border-slate-200 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-slate-600">
            <span>Awaiting Telegram Receipt</span>
            <Clock className="w-4 h-4" />
          </div>
          <div className="text-2xl font-bold text-slate-900 mt-2">{counts.pending}</div>
        </div>
        <div className="bg-white p-4 rounded-xl border border-emerald-200 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-emerald-700">
            <span>Verified &amp; Activated</span>
            <CheckCircle2 className="w-4 h-4" />
          </div>
          <div className="text-2xl font-bold text-slate-900 mt-2">{counts.verified}</div>
        </div>
        <div className="bg-white p-4 rounded-xl border border-rose-200 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-rose-700">
            <span>Rejected</span>
            <XCircle className="w-4 h-4" />
          </div>
          <div className="text-2xl font-bold text-slate-900 mt-2">{counts.rejected}</div>
        </div>
      </div>

      {error && (
        <div className="p-4 rounded-xl bg-rose-50 border border-rose-200 text-sm text-rose-700 flex items-center justify-between">
          <span>{error}</span>
          <button onClick={loadOrders} className="text-xs font-semibold underline">
            Retry
          </button>
        </div>
      )}

      {/* Filter & Search Bar */}
      <div className="bg-white p-4 rounded-2xl border border-slate-200 shadow-sm flex flex-col md:flex-row md:items-center md:justify-between gap-3">
        <div className="flex flex-wrap gap-2">
          {[
            { key: 'ALL', label: `All (${orders.length})` },
            { key: 'UNDER_REVIEW', label: `Under Review (${counts.underReview})` },
            { key: 'PENDING_EVIDENCE', label: `Awaiting Receipt (${counts.pending})` },
            { key: 'VERIFIED', label: `Approved (${counts.verified})` },
            { key: 'REJECTED', label: `Rejected (${counts.rejected})` },
          ].map((tab) => (
            <button
              key={tab.key}
              onClick={() => setStatusFilter(tab.key)}
              className={`px-3 py-1.5 rounded-lg text-xs font-semibold transition-colors ${
                statusFilter === tab.key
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
            placeholder="Search order ref, driver, phone..."
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            className="w-full pl-9 pr-3 py-2 text-xs bg-slate-50 border border-slate-200 rounded-xl focus:outline-none focus:ring-2 focus:ring-teal-500"
          />
        </div>
      </div>

      {/* Orders Table */}
      <div className="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse">
            <thead>
              <tr className="bg-slate-50 border-b border-slate-200 text-[11px] font-bold uppercase tracking-wider text-slate-500">
                <th className="py-3.5 px-4">Order Ref</th>
                <th className="py-3.5 px-4">Driver</th>
                <th className="py-3.5 px-4">Plan &amp; Fee</th>
                <th className="py-3.5 px-4">Method</th>
                <th className="py-3.5 px-4">Telegram Receipt</th>
                <th className="py-3.5 px-4">Status</th>
                <th className="py-3.5 px-4 text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 text-sm">
              {loading && orders.length === 0 ? (
                <tr>
                  <td colSpan={7} className="py-10 text-center text-slate-400 text-sm">
                    Loading payment orders...
                  </td>
                </tr>
              ) : filteredOrders.length === 0 ? (
                <tr>
                  <td colSpan={7} className="py-10 text-center text-slate-400 text-sm">
                    No subscription payment orders match your filter.
                  </td>
                </tr>
              ) : (
                filteredOrders.map((order) => {
                  const badge = STATUS_BADGES[order.status] || {
                    label: order.status,
                    cls: 'bg-slate-100 text-slate-700 border-slate-200',
                  };
                  return (
                    <tr key={order.id} className="hover:bg-slate-50/70 transition-colors">
                      <td className="py-3.5 px-4">
                        <div className="font-mono font-bold text-slate-900 text-xs">
                          {order.orderReference}
                        </div>
                        <div className="text-[11px] text-slate-400">
                          {new Date(order.createdAt).toLocaleString()}
                        </div>
                      </td>
                      <td className="py-3.5 px-4">
                        <div className="font-semibold text-slate-900 text-xs">
                          {order.customer?.fullName || 'Driver'}
                        </div>
                        <div className="text-[11px] text-slate-500 font-mono">
                          {order.customer?.phoneNumber}
                        </div>
                      </td>
                      <td className="py-3.5 px-4">
                        <div className="font-semibold text-slate-800 text-xs">
                          {order.plan?.name}
                        </div>
                        <div className="text-xs font-bold text-teal-700">{order.amountFormatted}</div>
                      </td>
                      <td className="py-3.5 px-4">
                        <span className="inline-flex items-center space-x-1 px-2 py-0.5 rounded bg-slate-100 text-slate-700 text-[11px] font-semibold">
                          <CreditCard className="w-3 h-3" />
                          <span>{order.paymentMethod}</span>
                        </span>
                        {order.providerReference && (
                          <div className="text-[11px] font-mono text-slate-500 mt-0.5">
                            Ref: {order.providerReference}
                          </div>
                        )}
                      </td>
                      <td className="py-3.5 px-4">
                        {order.evidences && order.evidences.length > 0 ? (
                          <span className="inline-flex items-center space-x-1 px-2.5 py-1 rounded-full bg-teal-50 text-teal-700 border border-teal-200 text-xs font-semibold">
                            <FileImage className="w-3.5 h-3.5" />
                            <span>{order.evidences.length} uploaded</span>
                          </span>
                        ) : (
                          <span className="text-xs text-slate-400">Not uploaded</span>
                        )}
                      </td>
                      <td className="py-3.5 px-4">
                        <span
                          className={`inline-flex px-2.5 py-1 rounded-full text-xs font-semibold border ${badge.cls}`}
                        >
                          {badge.label}
                        </span>
                      </td>
                      <td className="py-3.5 px-4 text-right">
                        <button
                          onClick={() => openOrderModal(order)}
                          className="inline-flex items-center space-x-1.5 px-3 py-1.5 rounded-lg bg-slate-900 hover:bg-slate-800 text-white text-xs font-semibold transition-colors"
                        >
                          <Eye className="w-3.5 h-3.5" />
                          <span>Review</span>
                        </button>
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>
      </div>

      {/* Receipt Review & Approval Modal */}
      {selectedOrder && (
        <div className="fixed inset-0 z-50 bg-slate-950/60 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="bg-white rounded-2xl border border-slate-200 shadow-xl max-w-4xl w-full max-h-[90vh] overflow-y-auto">
            <div className="p-5 border-b border-slate-200 flex items-center justify-between sticky top-0 bg-white z-10">
              <div>
                <div className="flex items-center space-x-2">
                  <h3 className="text-lg font-bold text-slate-900 font-mono">
                    {selectedOrder.orderReference}
                  </h3>
                  <span
                    className={`px-2.5 py-0.5 rounded-full text-xs font-semibold border ${
                      (STATUS_BADGES[selectedOrder.status] || { cls: 'bg-slate-100 text-slate-700' }).cls
                    }`}
                  >
                    {(STATUS_BADGES[selectedOrder.status] || { label: selectedOrder.status }).label}
                  </span>
                </div>
                <p className="text-xs text-slate-500 mt-0.5">
                  {selectedOrder.customer?.fullName} ({selectedOrder.customer?.phoneNumber}) •{' '}
                  {selectedOrder.plan?.name} • {selectedOrder.amountFormatted} via{' '}
                  {selectedOrder.paymentMethod}
                </p>
              </div>
              <button
                onClick={() => setSelectedOrder(null)}
                className="p-2 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <div className="p-6 grid grid-cols-1 lg:grid-cols-2 gap-6">
              {/* Left: Telegram Receipt Viewer */}
              <div className="space-y-3">
                <div className="flex items-center justify-between">
                  <h4 className="text-xs font-bold uppercase tracking-wider text-slate-500">
                    Telegram Receipt Screenshot
                  </h4>
                  {selectedOrder.evidences.length > 1 && (
                    <div className="flex space-x-1">
                      {selectedOrder.evidences.map((ev, idx) => (
                        <button
                          key={ev.id}
                          onClick={() => setSelectedEvidenceIdx(idx)}
                          className={`px-2 py-0.5 rounded text-xs font-semibold ${
                            selectedEvidenceIdx === idx
                              ? 'bg-teal-600 text-white'
                              : 'bg-slate-100 text-slate-600'
                          }`}
                        >
                          #{idx + 1}
                        </button>
                      ))}
                    </div>
                  )}
                </div>

                <div className="rounded-xl border border-slate-200 bg-slate-950 min-h-[320px] flex items-center justify-center overflow-hidden p-2">
                  {selectedOrder.evidences.length === 0 ? (
                    <div className="text-center text-slate-400 text-xs p-6">
                      No receipt image uploaded via Telegram yet.
                    </div>
                  ) : evidenceLoading ? (
                    <div className="text-slate-400 text-xs">Loading receipt image...</div>
                  ) : evidenceError ? (
                    <div className="text-rose-400 text-xs p-4 text-center">{evidenceError}</div>
                  ) : evidenceUrl ? (
                    <img
                      src={evidenceUrl}
                      alt="Submitted payment receipt"
                      className="max-h-[420px] w-auto object-contain rounded-lg"
                    />
                  ) : null}
                </div>

                {selectedOrder.customerNotes && (
                  <div className="p-3 rounded-xl bg-slate-50 border border-slate-200 text-xs text-slate-600">
                    <span className="font-semibold text-slate-800">Driver Note: </span>
                    {selectedOrder.customerNotes}
                  </div>
                )}
              </div>

              {/* Right: Validation & Decision Form */}
              <div className="space-y-5">
                {actionMessage && (
                  <div
                    className={`p-3 rounded-xl text-xs font-medium border ${
                      actionMessage.type === 'success'
                        ? 'bg-emerald-50 border-emerald-200 text-emerald-700'
                        : 'bg-rose-50 border-rose-200 text-rose-700'
                    }`}
                  >
                    {actionMessage.text}
                  </div>
                )}

                {selectedOrder.status === 'VERIFIED' ? (
                  <div className="p-4 rounded-xl bg-emerald-50 border border-emerald-200 space-y-2 text-xs text-emerald-800">
                    <div className="font-bold flex items-center space-x-1.5">
                      <CheckCircle2 className="w-4 h-4" />
                      <span>Payment Verified &amp; Subscription Activated</span>
                    </div>
                    <div>
                      Transaction Ref:{' '}
                      <span className="font-mono font-bold">{selectedOrder.providerReference}</span>
                    </div>
                    {selectedOrder.reviewedAt && (
                      <div>Reviewed At: {new Date(selectedOrder.reviewedAt).toLocaleString()}</div>
                    )}
                    {selectedOrder.adminNotes && <div>Notes: {selectedOrder.adminNotes}</div>}
                  </div>
                ) : (
                  <>
                    {/* Approve Section */}
                    <div className="p-4 rounded-xl border border-emerald-200 bg-emerald-50/40 space-y-3">
                      <h4 className="text-sm font-bold text-emerald-900">
                        Approve &amp; Activate Subscription
                      </h4>
                      <div>
                        <label className="block text-xs font-semibold text-slate-700 mb-1">
                          Verified Telebirr / Bank Reference *
                        </label>
                        <input
                          type="text"
                          placeholder="e.g. TB-98234129 or CBE-112233"
                          value={txRef}
                          onChange={(e) => setTxRef(e.target.value)}
                          className="w-full px-3 py-2 text-xs font-mono bg-white border border-slate-200 rounded-lg focus:outline-none focus:ring-2 focus:ring-emerald-500"
                        />
                      </div>
                      <div className="grid grid-cols-2 gap-3">
                        <div>
                          <label className="block text-xs font-semibold text-slate-700 mb-1">
                            Verified Amount (ETB)
                          </label>
                          <input
                            type="number"
                            step="0.01"
                            value={verifiedAmountEtb}
                            onChange={(e) => setVerifiedAmountEtb(e.target.value)}
                            className="w-full px-3 py-2 text-xs bg-white border border-slate-200 rounded-lg focus:outline-none focus:ring-2 focus:ring-emerald-500"
                          />
                        </div>
                        <div>
                          <label className="block text-xs font-semibold text-slate-700 mb-1">
                            Admin Notes (Optional)
                          </label>
                          <input
                            type="text"
                            placeholder="Matched Telebirr statement"
                            value={adminNotes}
                            onChange={(e) => setAdminNotes(e.target.value)}
                            className="w-full px-3 py-2 text-xs bg-white border border-slate-200 rounded-lg focus:outline-none focus:ring-2 focus:ring-emerald-500"
                          />
                        </div>
                      </div>
                      <button
                        onClick={handleApprove}
                        disabled={actionLoading}
                        className="w-full py-2.5 rounded-xl bg-emerald-600 hover:bg-emerald-500 disabled:opacity-60 text-white text-xs font-bold flex items-center justify-center space-x-1.5"
                      >
                        <CheckCircle2 className="w-4 h-4" />
                        <span>{actionLoading ? 'Processing...' : 'Approve & Activate Plan'}</span>
                      </button>
                    </div>

                    {/* Reject Section */}
                    <div className="p-4 rounded-xl border border-rose-200 bg-rose-50/40 space-y-3">
                      <h4 className="text-sm font-bold text-rose-900">Reject Payment Order</h4>
                      <div>
                        <label className="block text-xs font-semibold text-slate-700 mb-1">
                          Rejection Reason (Sent to Driver) *
                        </label>
                        <input
                          type="text"
                          placeholder="e.g. Receipt blurry or transaction reference not found"
                          value={rejectionReason}
                          onChange={(e) => setRejectionReason(e.target.value)}
                          className="w-full px-3 py-2 text-xs bg-white border border-slate-200 rounded-lg focus:outline-none focus:ring-2 focus:ring-rose-500"
                        />
                      </div>
                      <button
                        onClick={handleReject}
                        disabled={actionLoading}
                        className="w-full py-2.5 rounded-xl bg-rose-600 hover:bg-rose-500 disabled:opacity-60 text-white text-xs font-bold flex items-center justify-center space-x-1.5"
                      >
                        <XCircle className="w-4 h-4" />
                        <span>{actionLoading ? 'Processing...' : 'Reject Order'}</span>
                      </button>
                    </div>
                  </>
                )}
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
