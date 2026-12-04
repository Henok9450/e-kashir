'use client';

import React, { useState, useMemo } from 'react';
import { 
  FileText, 
  Download, 
  CheckCircle2, 
  Calendar, 
  Printer, 
  ShieldCheck, 
  Filter, 
  RotateCcw, 
  Search, 
  ArrowRight,
  Zap,
  TrendingUp,
  CreditCard,
  Banknote
} from 'lucide-react';

interface ReportTripItem {
  id: string;
  date: string;
  time: string;
  routeName: string;
  routePresetId?: string;
  paymentMethod: 'TELEBIRR' | 'CASH' | 'SPLIT';
  fareETB: number;
  cashETB: number;
  telebirrETB: number;
  outstandingETB: number;
  payerName?: string;
  telebirrRef?: string;
  status: 'SETTLED' | 'OUTSTANDING' | 'OVERPAID';
}

export default function ReportsPage() {
  // 1. Filtering State
  const [datePreset, setDatePreset] = useState<'today' | 'yesterday' | 'week' | 'month' | 'custom'>('today');
  const [startDate, setStartDate] = useState('2026-11-16');
  const [endDate, setEndDate] = useState('2026-11-16');
  const [paymentMethodFilter, setPaymentMethodFilter] = useState<'ALL' | 'TELEBIRR' | 'CASH' | 'SPLIT'>('ALL');
  const [routeFilter, setRouteFilter] = useState<string>('ALL');
  const [statusFilter, setStatusFilter] = useState<'ALL' | 'SETTLED' | 'OUTSTANDING'>('ALL');
  const [searchQuery, setSearchQuery] = useState('');

  // 2. Comprehensive Dataset
  const allTrips: ReportTripItem[] = [
    {
      id: 'TR-20261116-4B55',
      date: '2026-11-16',
      time: '14:40',
      routeName: 'Bole Airport → Megenagna',
      paymentMethod: 'TELEBIRR',
      fareETB: 5.00,
      cashETB: 0.00,
      telebirrETB: 5.00,
      outstandingETB: 0.00,
      payerName: 'Belayneh Tena (2519****1233)',
      telebirrRef: 'DKG19DTNQB',
      status: 'SETTLED',
    },
    {
      id: 'TR-20261116-0012',
      date: '2026-11-16',
      time: '14:15',
      routeName: 'Bole Airport → Megenagna',
      paymentMethod: 'SPLIT',
      fareETB: 850.00,
      cashETB: 100.00,
      telebirrETB: 750.00,
      outstandingETB: 0.00,
      payerName: 'Multi-Passenger Minibus (5 pax)',
      telebirrRef: 'TXN882910',
      status: 'SETTLED',
    },
    {
      id: 'TR-20261116-0001',
      date: '2026-11-16',
      time: '11:30',
      routeName: 'Megenagna → Piassa',
      paymentMethod: 'SPLIT',
      fareETB: 400.00,
      cashETB: 100.00,
      telebirrETB: 300.00,
      outstandingETB: 0.00,
      payerName: 'Kidus Tilahun',
      telebirrRef: 'TB-992818',
      status: 'SETTLED',
    },
    {
      id: 'TR-20261116-0002',
      date: '2026-11-16',
      time: '09:45',
      routeName: 'Piassa → Kazanchis',
      paymentMethod: 'TELEBIRR',
      fareETB: 350.00,
      cashETB: 0.00,
      telebirrETB: 350.00,
      outstandingETB: 0.00,
      payerName: 'Almaz Ayana',
      telebirrRef: 'TX-5A9B8C7D',
      status: 'SETTLED',
    },
    {
      id: 'TR-20261116-0003',
      date: '2026-11-16',
      time: '08:15',
      routeName: 'Merkato → Bole',
      paymentMethod: 'SPLIT',
      fareETB: 250.00,
      cashETB: 100.00,
      telebirrETB: 0.00,
      outstandingETB: 150.00,
      payerName: 'Ermias Hagos',
      status: 'OUTSTANDING',
    },
    {
      id: 'TR-20261115-0010',
      date: '2026-11-15',
      time: '17:30',
      routeName: 'Megenagna → CMC',
      paymentMethod: 'TELEBIRR',
      fareETB: 480.00,
      cashETB: 0.00,
      telebirrETB: 480.00,
      outstandingETB: 0.00,
      payerName: 'Selamawit Kebede',
      telebirrRef: 'TB-119933',
      status: 'SETTLED',
    },
    {
      id: 'TR-20261115-0009',
      date: '2026-11-15',
      time: '15:10',
      routeName: 'Bole Airport → Megenagna',
      paymentMethod: 'CASH',
      fareETB: 300.00,
      cashETB: 300.00,
      telebirrETB: 0.00,
      outstandingETB: 0.00,
      payerName: 'Tariku Bekele',
      status: 'SETTLED',
    },
    {
      id: 'TR-20261114-0008',
      date: '2026-11-14',
      time: '12:00',
      routeName: 'Piassa → Kazanchis',
      paymentMethod: 'TELEBIRR',
      fareETB: 640.00,
      cashETB: 0.00,
      telebirrETB: 640.00,
      outstandingETB: 0.00,
      payerName: 'Dawit Mengistu',
      telebirrRef: 'TB-448822',
      status: 'SETTLED',
    },
  ];

  // 3. Filter Application
  const filteredTrips = useMemo(() => {
    return allTrips.filter((item) => {
      // Date filter
      if (datePreset === 'today' && item.date !== '2026-11-16') return false;
      if (datePreset === 'yesterday' && item.date !== '2026-11-15') return false;
      if (datePreset === 'week') {
        const d = new Date(item.date);
        const min = new Date('2026-11-10');
        if (d < min) return false;
      }
      if (datePreset === 'custom') {
        if (item.date < startDate || item.date > endDate) return false;
      }

      // Payment Method filter
      if (paymentMethodFilter !== 'ALL' && item.paymentMethod !== paymentMethodFilter) {
        return false;
      }

      // Route filter
      if (routeFilter !== 'ALL' && item.routeName !== routeFilter) {
        return false;
      }

      // Status filter
      if (statusFilter !== 'ALL' && item.status !== statusFilter) {
        return false;
      }

      // Search query
      if (searchQuery.trim() !== '') {
        const q = searchQuery.toLowerCase();
        const matches = 
          item.id.toLowerCase().includes(q) ||
          item.routeName.toLowerCase().includes(q) ||
          (item.payerName && item.payerName.toLowerCase().includes(q)) ||
          (item.telebirrRef && item.telebirrRef.toLowerCase().includes(q));
        if (!matches) return false;
      }

      return true;
    });
  }, [datePreset, startDate, endDate, paymentMethodFilter, routeFilter, statusFilter, searchQuery]);

  // 4. Aggregate Computations
  const totalAgreedFare = filteredTrips.reduce((acc, t) => acc + t.fareETB, 0);
  const totalTelebirr = filteredTrips.reduce((acc, t) => acc + t.telebirrETB, 0);
  const totalCash = filteredTrips.reduce((acc, t) => acc + t.cashETB, 0);
  const totalGrossCollected = totalTelebirr + totalCash;
  const totalOutstanding = filteredTrips.reduce((acc, t) => acc + t.outstandingETB, 0);
  const telebirrTxnCount = filteredTrips.filter((t) => t.telebirrETB > 0).length;
  const estimatedFuelExpense = Math.round(totalGrossCollected * 0.22);
  const netTakeHome = totalGrossCollected - estimatedFuelExpense;

  const handleResetFilters = () => {
    setDatePreset('today');
    setStartDate('2026-11-16');
    setEndDate('2026-11-16');
    setPaymentMethodFilter('ALL');
    setRouteFilter('ALL');
    setStatusFilter('ALL');
    setSearchQuery('');
  };

  const handleDownloadCsv = () => {
    window.open(`http://localhost:4000/api/v1/reports/export/csv?date=${datePreset === 'yesterday' ? '2026-11-15' : '2026-11-16'}`, '_blank');
  };

  return (
    <div className="space-y-6 max-w-6xl mx-auto">
      {/* Header Banner */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <div className="flex items-center space-x-2 text-teal-600 font-semibold text-xs uppercase tracking-wider mb-1">
            <span>Fleet Accounting Engine</span>
            <span>•</span>
            <span>Easy & Clear Financial Reports</span>
          </div>
          <h2 className="text-2xl font-bold text-slate-900 tracking-tight">
            Financial Reconciliation & Handover Reports
          </h2>
          <p className="text-sm text-slate-500">
            Verifiable settlements with multi-factor filtering by date, payment channel, route, and status
          </p>
        </div>

        <div className="flex items-center space-x-3">
          <button
            onClick={() => window.print()}
            className="px-3.5 py-2 rounded-xl bg-white border border-slate-200 hover:bg-slate-50 text-slate-700 font-medium text-xs flex items-center space-x-1.5 shadow-sm transition-all"
          >
            <Printer className="w-4 h-4" />
            <span>Print Report</span>
          </button>
          <button
            onClick={handleDownloadCsv}
            className="px-4 py-2 rounded-xl bg-teal-600 hover:bg-teal-500 text-white font-semibold text-xs flex items-center space-x-2 shadow-sm transition-all"
          >
            <Download className="w-4 h-4" />
            <span>Export Handover CSV</span>
          </button>
        </div>
      </div>

      {/* 1. EASY & CLEAR FILTERING COMPONENT */}
      <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm space-y-5">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pb-3 border-b border-slate-100">
          <div className="flex items-center space-x-2">
            <Filter className="w-4 h-4 text-teal-600" />
            <span className="font-bold text-sm text-slate-900 uppercase tracking-wider">
              Filter Reconciliation Data
            </span>
            <span className="text-xs bg-slate-100 text-slate-600 px-2 py-0.5 rounded-full font-mono">
              {filteredTrips.length} results matching
            </span>
          </div>

          <button
            onClick={handleResetFilters}
            className="text-xs font-semibold text-teal-600 hover:text-teal-700 flex items-center space-x-1 transition-colors self-start sm:self-auto"
          >
            <RotateCcw className="w-3.5 h-3.5" />
            <span>Reset All Filters</span>
          </button>
        </div>

        {/* Filter Controls Grid */}
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
          {/* A. Quick Date Filter */}
          <div>
            <label className="block text-xs font-bold text-slate-700 mb-1.5">
              Date Period
            </label>
            <div className="grid grid-cols-2 gap-1.5 bg-slate-100 p-1 rounded-xl">
              <button
                onClick={() => setDatePreset('today')}
                className={`py-1.5 text-xs font-semibold rounded-lg transition-all ${
                  datePreset === 'today'
                    ? 'bg-white text-teal-700 shadow-sm font-bold'
                    : 'text-slate-600 hover:text-slate-900'
                }`}
              >
                Today (16 Nov)
              </button>
              <button
                onClick={() => setDatePreset('yesterday')}
                className={`py-1.5 text-xs font-semibold rounded-lg transition-all ${
                  datePreset === 'yesterday'
                    ? 'bg-white text-teal-700 shadow-sm font-bold'
                    : 'text-slate-600 hover:text-slate-900'
                }`}
              >
                Yesterday
              </button>
              <button
                onClick={() => setDatePreset('week')}
                className={`py-1.5 text-xs font-semibold rounded-lg transition-all ${
                  datePreset === 'week'
                    ? 'bg-white text-teal-700 shadow-sm font-bold'
                    : 'text-slate-600 hover:text-slate-900'
                }`}
              >
                Last 7 Days
              </button>
              <button
                onClick={() => setDatePreset('month')}
                className={`py-1.5 text-xs font-semibold rounded-lg transition-all ${
                  datePreset === 'month'
                    ? 'bg-white text-teal-700 shadow-sm font-bold'
                    : 'text-slate-600 hover:text-slate-900'
                }`}
              >
                This Month
              </button>
            </div>
          </div>

          {/* B. Payment Channel Filter */}
          <div>
            <label className="block text-xs font-bold text-slate-700 mb-1.5">
              Payment Method
            </label>
            <select
              value={paymentMethodFilter}
              onChange={(e: any) => setPaymentMethodFilter(e.target.value)}
              className="w-full text-xs p-2.5 bg-slate-50 border border-slate-200 rounded-xl font-medium focus:ring-2 focus:ring-teal-500 focus:outline-none"
            >
              <option value="ALL">All Methods (Telebirr + Cash + Split)</option>
              <option value="TELEBIRR">Telebirr / Digital Only</option>
              <option value="CASH">Cash Only</option>
              <option value="SPLIT">Split Payments (Cash + Telebirr)</option>
            </select>
          </div>

          {/* C. Route Corridor Filter */}
          <div>
            <label className="block text-xs font-bold text-slate-700 mb-1.5">
              Route Corridor
            </label>
            <select
              value={routeFilter}
              onChange={(e) => setRouteFilter(e.target.value)}
              className="w-full text-xs p-2.5 bg-slate-50 border border-slate-200 rounded-xl font-medium focus:ring-2 focus:ring-teal-500 focus:outline-none"
            >
              <option value="ALL">All Routes & Corridors</option>
              <option value="Bole Airport → Megenagna">Bole Airport → Megenagna</option>
              <option value="Megenagna → Piassa">Megenagna → Piassa</option>
              <option value="Piassa → Kazanchis">Piassa → Kazanchis</option>
              <option value="Merkato → Bole">Merkato → Bole</option>
              <option value="Megenagna → CMC">Megenagna → CMC</option>
            </select>
          </div>

          {/* D. Status & Search */}
          <div>
            <label className="block text-xs font-bold text-slate-700 mb-1.5">
              Search by Payer / Reference
            </label>
            <div className="relative">
              <Search className="w-3.5 h-3.5 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
              <input
                type="text"
                placeholder="e.g. Belayneh, DKG19DTNQB..."
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                className="w-full pl-8 pr-3 py-2 text-xs bg-slate-50 border border-slate-200 rounded-xl focus:ring-2 focus:ring-teal-500 focus:outline-none"
              />
            </div>
          </div>
        </div>
      </div>

      {/* 2. SUMMARY KPI STAT CARDS */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="bg-slate-900 text-white p-5 rounded-2xl shadow-sm border border-slate-800 flex flex-col justify-between">
          <div>
            <div className="text-xs font-bold text-teal-400 uppercase tracking-wider">
              Total Gross Revenue
            </div>
            <div className="text-3xl font-black mt-1">
              ETB {totalGrossCollected.toFixed(2)}
            </div>
          </div>
          <div className="text-xs text-slate-400 mt-2 flex items-center space-x-1">
            <CheckCircle2 className="w-3.5 h-3.5 text-teal-400" />
            <span>{filteredTrips.length} Journeys Accounted</span>
          </div>
        </div>

        <div className="bg-white p-5 rounded-2xl border border-teal-200 shadow-sm flex flex-col justify-between">
          <div>
            <div className="text-xs font-bold text-teal-700 uppercase tracking-wider flex items-center justify-between">
              <span>Telebirr Reconciled</span>
              <CreditCard className="w-4 h-4 text-teal-600" />
            </div>
            <div className="text-2xl font-bold text-teal-900 mt-1">
              ETB {totalTelebirr.toFixed(2)}
            </div>
          </div>
          <div className="text-xs text-teal-600 mt-2 font-medium">
            {telebirrTxnCount} Digital Transactions
          </div>
        </div>

        <div className="bg-white p-5 rounded-2xl border border-emerald-200 shadow-sm flex flex-col justify-between">
          <div>
            <div className="text-xs font-bold text-emerald-700 uppercase tracking-wider flex items-center justify-between">
              <span>Physical Cash in Hand</span>
              <Banknote className="w-4 h-4 text-emerald-600" />
            </div>
            <div className="text-2xl font-bold text-emerald-900 mt-1">
              ETB {totalCash.toFixed(2)}
            </div>
          </div>
          <div className="text-xs text-emerald-600 mt-2 font-medium">
            100% Collected by Driver
          </div>
        </div>

        <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-sm flex flex-col justify-between">
          <div>
            <div className="text-xs font-bold text-slate-500 uppercase tracking-wider flex items-center justify-between">
              <span>Net Driver Take-Home</span>
              <ShieldCheck className="w-4 h-4 text-emerald-500" />
            </div>
            <div className="text-2xl font-bold text-slate-900 mt-1">
              ETB {netTakeHome.toFixed(2)}
            </div>
          </div>
          <div className="text-xs text-slate-400 mt-2">
            After ETB {estimatedFuelExpense.toFixed(2)} fuel
          </div>
        </div>
      </div>

      {/* 3. OFFICIAL SETTLEMENT HANDOVER SHEET */}
      <div className="bg-white rounded-2xl border border-slate-200 shadow-sm p-8 space-y-8">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between pb-6 border-b border-slate-100 gap-4">
          <div>
            <div className="text-xs uppercase font-bold text-teal-600 tracking-wider">
              RideLedger Driver Reconciliation Sheet
            </div>
            <h3 className="text-xl font-bold text-slate-900 mt-1">
              Addis Ababa Fleet Driver Statement
            </h3>
            <div className="text-xs text-slate-500 mt-0.5">
              Settlement Range: {datePreset === 'today' ? '16 Nov 2026 (Today)' : datePreset === 'yesterday' ? '15 Nov 2026' : 'Custom Period'} • Driver: Abebe Bikila (0911223344) • Plate: 03-A44556
            </div>
          </div>

          <div className="text-right flex items-center space-x-2">
            <span className="inline-flex items-center px-3 py-1 rounded-full text-xs font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200">
              <CheckCircle2 className="w-3.5 h-3.5 mr-1" />
              Verified Balanced
            </span>
          </div>
        </div>

        {/* Itemized Trips Table */}
        <div className="space-y-4">
          <div className="flex items-center justify-between">
            <h4 className="text-xs font-bold uppercase tracking-wider text-slate-500">
              Itemized Completed Journeys & Payment Receipts ({filteredTrips.length})
            </h4>
            {totalOutstanding > 0 && (
              <span className="text-xs font-bold text-amber-600 bg-amber-50 px-2 py-0.5 rounded-md border border-amber-200">
                Outstanding Balance: ETB {totalOutstanding.toFixed(2)}
              </span>
            )}
          </div>

          <div className="rounded-xl border border-slate-200 overflow-hidden text-xs">
            <table className="w-full text-left">
              <thead className="bg-slate-50 text-slate-500 font-semibold border-b border-slate-200">
                <tr>
                  <th className="px-4 py-3">Time / ID</th>
                  <th className="px-4 py-3">Route Corridor</th>
                  <th className="px-4 py-3">Payer / Reference</th>
                  <th className="px-4 py-3">Method</th>
                  <th className="px-4 py-3">Telebirr</th>
                  <th className="px-4 py-3">Cash</th>
                  <th className="px-4 py-3">Total</th>
                  <th className="px-4 py-3">Status</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {filteredTrips.length === 0 ? (
                  <tr>
                    <td colSpan={8} className="px-4 py-8 text-center text-slate-400">
                      No journeys match the selected filter criteria.
                    </td>
                  </tr>
                ) : (
                  filteredTrips.map((t) => (
                    <tr key={t.id} className="hover:bg-slate-50/70 transition-colors">
                      <td className="px-4 py-3 font-mono font-medium text-slate-900">
                        <div>{t.time}</div>
                        <div className="text-[10px] text-slate-400">{t.id}</div>
                      </td>
                      <td className="px-4 py-3 font-medium text-slate-800">
                        {t.routeName}
                      </td>
                      <td className="px-4 py-3">
                        <div className="font-semibold text-slate-900">{t.payerName || 'Anonymous Pax'}</div>
                        {t.telebirrRef && (
                          <div className="font-mono text-[10px] text-teal-600">
                            Ref: {t.telebirrRef}
                          </div>
                        )}
                      </td>
                      <td className="px-4 py-3">
                        <span className={`inline-flex px-2 py-0.5 rounded text-[10px] font-bold ${
                          t.paymentMethod === 'TELEBIRR'
                            ? 'bg-teal-50 text-teal-700 border border-teal-200'
                            : t.paymentMethod === 'CASH'
                            ? 'bg-emerald-50 text-emerald-700 border border-emerald-200'
                            : 'bg-indigo-50 text-indigo-700 border border-indigo-200'
                        }`}>
                          {t.paymentMethod}
                        </span>
                      </td>
                      <td className="px-4 py-3 font-bold text-teal-700">
                        {t.telebirrETB > 0 ? `ETB ${t.telebirrETB.toFixed(2)}` : '—'}
                      </td>
                      <td className="px-4 py-3 font-bold text-emerald-700">
                        {t.cashETB > 0 ? `ETB ${t.cashETB.toFixed(2)}` : '—'}
                      </td>
                      <td className="px-4 py-3 font-black text-slate-900">
                        ETB {t.fareETB.toFixed(2)}
                      </td>
                      <td className="px-4 py-3">
                        {t.status === 'SETTLED' ? (
                          <span className="text-emerald-600 font-semibold flex items-center space-x-1">
                            <CheckCircle2 className="w-3.5 h-3.5" />
                            <span>Settled</span>
                          </span>
                        ) : (
                          <span className="text-amber-600 font-bold">
                            Unpaid: ETB {t.outstandingETB.toFixed(2)}
                          </span>
                        )}
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </div>

        {/* Audit Verification Footer */}
        <div className="pt-6 border-t border-slate-100 flex flex-col sm:flex-row sm:items-center justify-between text-xs text-slate-400 gap-2">
          <div>Immutable Audit Stamp: AUD-20261116-ET89</div>
          <div>Authorized Fleet Signature: _______________________</div>
        </div>
      </div>
    </div>
  );
}
