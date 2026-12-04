'use client';

import React, { useEffect, useState } from 'react';
import { 
  Car, 
  Search, 
  CheckCircle2, 
  Clock, 
  AlertTriangle, 
  ArrowRight,
  Check, 
  X, 
  Eye, 
  Sparkles,
  MapPin,
  Plus,
  Navigation,
  Zap,
  Play,
  Square,
  Star,
  RefreshCw
} from 'lucide-react';

interface RoutePreset {
  id: string;
  name: string;
  startLocation: string;
  destination: string;
  intermediateStops?: string[];
  defaultFareCents?: number;
  isFavorite: boolean;
  tripsCount: number;
}

interface PaymentItem {
  id: string;
  amountETB: string;
  amountCents: number;
  reference: string;
  sender: string;
  time: string;
  rawSms: string;
  status: string;
}

export default function TripsPage() {
  const [activeTab, setActiveTab] = useState<'active' | 'routes' | 'history'>('active');
  const [routes, setRoutes] = useState<RoutePreset[]>([]);
  const [activeTrip, setActiveTrip] = useState<any>(null);
  const [tripsHistory, setTripsHistory] = useState<any[]>([]);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState('');
  const [simulating, setSimulating] = useState(false);
  const [elapsedSecs, setElapsedSecs] = useState(745);

  // Auto-registered live Telebirr payment stream
  const [livePayments, setLivePayments] = useState<PaymentItem[]>([
    {
      id: 'AUTO-101',
      amountETB: '50.00',
      amountCents: 5000,
      reference: 'TXN882910',
      sender: 'Hanna Mengistu (0911442211)',
      time: '14:15:20',
      rawSms: 'You have received ETB 50.00 from HANNA MENGISTU (0911442211) on 16/11/2026 14:15:20. Transaction number is TXN882910.',
      status: 'AUTOMATICALLY_REGISTERED',
    },
    {
      id: 'AUTO-102',
      amountETB: '100.00',
      amountCents: 10000,
      reference: 'TXN882911',
      sender: 'Tewodros Kassahun (0922883399)',
      time: '14:17:05',
      rawSms: 'You have received ETB 100.00 from TEWODROS KASSAHUN (0922883399) on 16/11/2026 14:17:05. Transaction number is TXN882911.',
      status: 'AUTOMATICALLY_REGISTERED',
    },
  ]);

  // Route form state
  const [newRouteName, setNewRouteName] = useState('');
  const [newStart, setNewStart] = useState('');
  const [newDest, setNewDest] = useState('');
  const [newStops, setNewStops] = useState('');
  const [newFare, setNewFare] = useState('100');
  const [showAddRoute, setShowAddRoute] = useState(false);

  // Fetch routes and active trip from backend
  const refreshData = async () => {
    try {
      const [routesRes, activeRes, historyRes] = await Promise.allSettled([
        fetch('http://localhost:4000/api/v1/routes', { headers: { Authorization: 'Bearer mock' } }),
        fetch('http://localhost:4000/api/v1/trips/active', { headers: { Authorization: 'Bearer mock' } }),
        fetch('http://localhost:4000/api/v1/trips', { headers: { Authorization: 'Bearer mock' } }),
      ]);

      if (routesRes.status === 'fulfilled' && routesRes.value.ok) {
        const rData = await routesRes.value.json();
        setRoutes(rData.presets || []);
      }

      if (activeRes.status === 'fulfilled' && activeRes.value.ok) {
        const aData = await activeRes.value.json();
        if (aData.active && aData.trip) {
          setActiveTrip(aData.trip);
          if (aData.elapsedSeconds) setElapsedSecs(aData.elapsedSeconds);
        }
      }

      if (historyRes.status === 'fulfilled' && historyRes.value.ok) {
        const hData = await historyRes.value.json();
        setTripsHistory(hData.trips || []);
      }
    } catch (e) {
      console.warn('Backend fetch error', e);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    refreshData();
    const interval = setInterval(() => {
      setElapsedSecs((prev) => prev + 1);
    }, 1000);
    return () => clearInterval(interval);
  }, []);

  const formatTimer = (totalSeconds: number) => {
    const mins = Math.floor(totalSeconds / 60);
    const secs = totalSeconds % 60;
    const hrs = Math.floor(mins / 60);
    const remMins = mins % 60;
    if (hrs > 0) {
      return `${hrs.toString().padStart(2, '0')}:${remMins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}`;
    }
    return `${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}`;
  };

  // Simulate an incoming passenger Telebirr payment
  const handleSimulatePayment = async () => {
    setSimulating(true);
    const randAmt = [50, 80, 100, 120, 150][Math.floor(Math.random() * 5)];
    const randRef = `TB${Math.floor(100000 + Math.random() * 900000)}`;
    const now = new Date();
    const timeStr = now.toTimeString().split(' ')[0];
    const rawSms = `You have received ETB ${randAmt}.00 from PASSENGER (${randRef.slice(-4)}) on 16/11/2026 ${timeStr}. Transaction number is ${randRef}.`;

    try {
      if (activeTrip?.id) {
        await fetch(`http://localhost:4000/api/v1/trips/${activeTrip.id}/active-sms`, {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            Authorization: 'Bearer mock',
          },
          body: JSON.stringify({
            rawSms,
            smsReceivedAt: now.toISOString(),
          }),
        });
      }
    } catch (err) {
      console.warn('Simulation backend call', err);
    }

    const newItem: PaymentItem = {
      id: `AUTO-${Date.now().toString().slice(-4)}`,
      amountETB: `${randAmt}.00`,
      amountCents: randAmt * 100,
      reference: randRef,
      sender: `Passenger (${randRef.slice(-4)})`,
      time: timeStr,
      rawSms,
      status: 'AUTOMATICALLY_REGISTERED',
    };

    setLivePayments((prev) => [newItem, ...prev]);
    setSimulating(false);
  };

  // Quick activate a route preset
  const handleActivateRoute = async (routeId: string) => {
    try {
      const res = await fetch(`http://localhost:4000/api/v1/trips/activate-route/${routeId}`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: 'Bearer mock',
        },
        body: JSON.stringify({ vehicleRegistration: '03-A44556' }),
      });
      if (res.ok) {
        alert('Route Activated! Active Trip session started with SMS monitoring enabled.');
        refreshData();
        setActiveTab('active');
      } else {
        const err = await res.json();
        alert(`Failed to activate: ${err.message || 'Another trip is already active.'}`);
      }
    } catch (e: any) {
      alert(`Activation error: ${e.message}`);
    }
  };

  // Close active trip
  const handleCloseActiveTrip = async () => {
    if (!activeTrip?.id) return;
    const cashStr = prompt('Enter physical cash collected on this route journey (ETB):', '100');
    if (cashStr === null) return;
    const cashCents = Math.round(parseFloat(cashStr || '0') * 100);

    try {
      const res = await fetch(`http://localhost:4000/api/v1/trips/${activeTrip.id}/close`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: 'Bearer mock',
        },
        body: JSON.stringify({ cashReceivedCents: cashCents }),
      });
      if (res.ok) {
        const data = await res.json();
        alert(`Trip Closed Successfully!\n\nDuration: ${data.durationFormatted}\nTelebirr: ETB ${data.summary.telebirrCollectedETB} (${data.summary.transactionCount} transactions)\nCash: ETB ${data.summary.cashCollectedETB}\nTotal: ETB ${data.summary.totalRevenueETB}`);
        setActiveTrip(null);
        refreshData();
      } else {
        alert('Failed to close trip.');
      }
    } catch (e: any) {
      alert(`Error closing trip: ${e.message}`);
    }
  };

  // Create new route preset
  const handleCreateRoute = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      const res = await fetch('http://localhost:4000/api/v1/routes', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: 'Bearer mock',
        },
        body: JSON.stringify({
          name: newRouteName,
          startLocation: newStart,
          destination: newDest,
          intermediateStops: newStops ? newStops.split(',').map((s) => s.trim()) : [],
          defaultFareCents: parseFloat(newFare) * 100,
        }),
      });
      if (res.ok) {
        setShowAddRoute(false);
        setNewRouteName('');
        setNewStart('');
        setNewDest('');
        setNewStops('');
        refreshData();
      }
    } catch (err: any) {
      alert(`Create route error: ${err.message}`);
    }
  };

  const totalTelebirrCents = livePayments.reduce((acc, p) => acc + p.amountCents, 0);

  return (
    <div className="space-y-8 max-w-7xl mx-auto">
      {/* Top Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <div className="flex items-center space-x-2 text-teal-600 font-semibold text-xs uppercase tracking-wider">
            <span>Ethiopian Shared Minibus & Taxi Operations</span>
            <span>•</span>
            <span>Zero-Confirmation Telebirr Engine</span>
          </div>
          <h2 className="text-2xl font-bold text-slate-900 tracking-tight">Routes, Active Journeys & Collections</h2>
        </div>

        {/* Tab Controls */}
        <div className="flex items-center space-x-2 bg-slate-100 p-1 rounded-xl border border-slate-200">
          <button
            onClick={() => setActiveTab('active')}
            className={`px-3.5 py-1.5 text-xs font-semibold rounded-lg transition-all flex items-center space-x-1.5 ${
              activeTab === 'active'
                ? 'bg-white text-slate-900 shadow-sm'
                : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            <span className="flex h-2 w-2 relative">
              <span className="animate-ping absolute inline-flex h-full w-full rounded-full bg-emerald-400 opacity-75"></span>
              <span className="relative inline-flex rounded-full h-2 w-2 bg-emerald-500"></span>
            </span>
            <span>Active Journey</span>
          </button>
          <button
            onClick={() => setActiveTab('routes')}
            className={`px-3.5 py-1.5 text-xs font-semibold rounded-lg transition-all flex items-center space-x-1.5 ${
              activeTab === 'routes'
                ? 'bg-white text-slate-900 shadow-sm'
                : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            <Navigation className="w-3.5 h-3.5" />
            <span>Route Presets ({routes.length})</span>
          </button>
          <button
            onClick={() => setActiveTab('history')}
            className={`px-3.5 py-1.5 text-xs font-semibold rounded-lg transition-all flex items-center space-x-1.5 ${
              activeTab === 'history'
                ? 'bg-white text-slate-900 shadow-sm'
                : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            <Clock className="w-3.5 h-3.5" />
            <span>History ({tripsHistory.length})</span>
          </button>
        </div>
      </div>

      {/* TAB 1: ACTIVE JOURNEY SESSION */}
      {activeTab === 'active' && (
        <div className="space-y-6">
          <div className="bg-slate-900 text-white rounded-3xl p-6 sm:p-8 shadow-xl border border-slate-800 space-y-6">
            <div className="flex flex-col md:flex-row md:items-center justify-between gap-4 border-b border-slate-800 pb-6">
              <div>
                <div className="flex items-center space-x-2">
                  <span className="inline-flex items-center px-2.5 py-0.5 rounded-full text-[11px] font-bold bg-emerald-500/20 text-emerald-400 border border-emerald-500/30">
                    ● SMS MONITORING ACTIVE
                  </span>
                  <span className="text-xs text-slate-400 font-mono">
                    Trip: {activeTrip?.id || 'TR-202611-00125'}
                  </span>
                </div>
                <h3 className="text-xl sm:text-2xl font-black text-white mt-2 flex items-center space-x-2">
                  <span>{activeTrip?.routeName || 'Bole Airport → Megenagna'}</span>
                  <span className="text-xs font-normal text-slate-400 bg-slate-800 px-2 py-1 rounded-md">
                    Minibus Code-3
                  </span>
                </h3>
                <div className="text-xs text-slate-400 mt-1 flex items-center space-x-2">
                  <span>Started: 14:10</span>
                  <span>•</span>
                  <span className="text-emerald-400 font-mono font-bold">Elapsed: {formatTimer(elapsedSecs)}</span>
                  <span>•</span>
                  <span>Driver: Abebe Bikila (0911223344)</span>
                </div>
              </div>

              {/* Actions & Simulator */}
              <div className="flex flex-wrap items-center gap-3">
                <button
                  onClick={handleSimulatePayment}
                  disabled={simulating}
                  className="px-4 py-2 bg-teal-600 hover:bg-teal-500 text-white text-xs font-bold rounded-xl transition-all shadow-md shadow-teal-500/20 flex items-center space-x-2 disabled:opacity-50"
                >
                  <Sparkles className="w-4 h-4" />
                  <span>{simulating ? 'Processing...' : 'Simulate Incoming Telebirr SMS'}</span>
                </button>

                <button
                  onClick={handleCloseActiveTrip}
                  className="px-4 py-2 bg-red-600 hover:bg-red-500 text-white text-xs font-bold rounded-xl transition-all shadow-md shadow-red-600/20 flex items-center space-x-2"
                >
                  <Square className="w-4 h-4 fill-white" />
                  <span>CLOSE JOURNEY & SETTLE</span>
                </button>
              </div>
            </div>

            {/* Live Collection Stat Cards */}
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
              <div className="bg-slate-800/80 p-5 rounded-2xl border border-slate-700/80">
                <div className="text-xs uppercase font-bold text-slate-400 tracking-wider">
                  Telebirr Digital Collected
                </div>
                <div className="text-3xl font-black text-teal-400 mt-1">
                  ETB {(totalTelebirrCents / 100).toFixed(2)}
                </div>
                <div className="text-xs text-slate-400 mt-1 flex items-center space-x-1">
                  <CheckCircle2 className="w-3.5 h-3.5 text-teal-400" />
                  <span>100% Zero-Confirmation Registered</span>
                </div>
              </div>

              <div className="bg-slate-800/80 p-5 rounded-2xl border border-slate-700/80">
                <div className="text-xs uppercase font-bold text-slate-400 tracking-wider">
                  Telebirr Transactions
                </div>
                <div className="text-3xl font-black text-white mt-1">
                  {livePayments.length} Payments
                </div>
                <div className="text-xs text-slate-400 mt-1">
                  Average: ETB {livePayments.length > 0 ? (totalTelebirrCents / (livePayments.length * 100)).toFixed(2) : '0.00'} / pax
                </div>
              </div>

              <div className="bg-slate-800/80 p-5 rounded-2xl border border-slate-700/80">
                <div className="text-xs uppercase font-bold text-slate-400 tracking-wider">
                  Last Telebirr Received
                </div>
                <div className="text-xl font-bold text-emerald-400 mt-1">
                  {livePayments[0] ? `+ETB ${livePayments[0].amountETB} (${livePayments[0].time})` : 'Awaiting payments...'}
                </div>
                <div className="text-xs text-slate-400 mt-1 font-mono">
                  {livePayments[0] ? `Ref: ${livePayments[0].reference}` : 'Telebirr 127/Ethio telecom'}
                </div>
              </div>
            </div>

            {/* Automatic Telebirr Stream Feed */}
            <div className="space-y-3">
              <div className="flex items-center justify-between">
                <div className="text-xs uppercase font-bold tracking-wider text-slate-300 flex items-center space-x-2">
                  <Zap className="w-4 h-4 text-teal-400" />
                  <span>Live Telebirr Payment Stream (Automatic Capture)</span>
                </div>
                <span className="text-xs text-slate-400">Driver verification not required</span>
              </div>

              <div className="space-y-3">
                {livePayments.map((p) => (
                  <div
                    key={p.id}
                    className="p-4 rounded-xl bg-slate-800/90 border border-teal-500/30 hover:border-teal-400 transition-all"
                  >
                    <div className="flex flex-col md:flex-row md:items-center justify-between gap-3">
                      <div className="space-y-1">
                        <div className="flex items-center space-x-2">
                          <span className="inline-flex items-center px-2 py-0.5 rounded text-[10px] font-bold bg-teal-500/20 text-teal-300 border border-teal-500/40">
                            AUTO-REGISTERED
                          </span>
                          <span className="text-xs font-mono text-slate-300">
                            Ref: {p.reference}
                          </span>
                          <span className="text-xs text-slate-400">• {p.time}</span>
                        </div>
                        <div className="text-sm font-semibold text-white">
                          Amount: <span className="text-teal-400 font-bold">ETB {p.amountETB}</span> • Sender: {p.sender}
                        </div>
                      </div>

                      <div className="flex items-center space-x-2 shrink-0">
                        <button
                          onClick={() => alert(`RAW SMS EVIDENCE VERBATIM:\n\n${p.rawSms}`)}
                          className="px-3 py-1.5 bg-slate-700 hover:bg-slate-600 text-slate-200 text-xs font-semibold rounded-lg flex items-center space-x-1"
                        >
                          <Eye className="w-3.5 h-3.5" />
                          <span>View SMS Proof</span>
                        </button>
                        <span className="text-xs text-emerald-400 font-bold flex items-center space-x-1 px-2 py-1 bg-emerald-500/10 rounded-md">
                          <CheckCircle2 className="w-3.5 h-3.5" />
                          <span>Saved to Ledger</span>
                        </span>
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          </div>
        </div>
      )}

      {/* TAB 2: ROUTE PRESET MANAGEMENT */}
      {activeTab === 'routes' && (
        <div className="space-y-6">
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
            <div>
              <h3 className="text-lg font-bold text-slate-900">Predefined Route Presets</h3>
              <p className="text-xs text-slate-500">
                Define regular taxi lines once and activate journeys with a single tap
              </p>
            </div>
            <button
              onClick={() => setShowAddRoute(!showAddRoute)}
              className="px-4 py-2 bg-teal-600 hover:bg-teal-500 text-white text-xs font-semibold rounded-xl flex items-center space-x-1.5 transition-all shadow-sm"
            >
              <Plus className="w-4 h-4" />
              <span>{showAddRoute ? 'Cancel' : 'Create New Route'}</span>
            </button>
          </div>

          {/* New Route Form */}
          {showAddRoute && (
            <form
              onSubmit={handleCreateRoute}
              className="bg-white p-6 rounded-2xl border border-teal-200 shadow-md space-y-4"
            >
              <div className="font-bold text-sm text-slate-900">Add Predefined Shared Taxi Route</div>
              <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-4 gap-4">
                <div>
                  <label className="block text-xs font-semibold text-slate-600 mb-1">Route Name</label>
                  <input
                    type="text"
                    required
                    placeholder="e.g. Bole Airport → Megenagna"
                    value={newRouteName}
                    onChange={(e) => setNewRouteName(e.target.value)}
                    className="w-full text-xs p-2.5 border rounded-xl border-slate-300 focus:ring-2 focus:ring-teal-500"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-slate-600 mb-1">Start Location</label>
                  <input
                    type="text"
                    required
                    placeholder="e.g. Bole Airport Terminal 2"
                    value={newStart}
                    onChange={(e) => setNewStart(e.target.value)}
                    className="w-full text-xs p-2.5 border rounded-xl border-slate-300 focus:ring-2 focus:ring-teal-500"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-slate-600 mb-1">Destination</label>
                  <input
                    type="text"
                    required
                    placeholder="e.g. Megenagna Square"
                    value={newDest}
                    onChange={(e) => setNewDest(e.target.value)}
                    className="w-full text-xs p-2.5 border rounded-xl border-slate-300 focus:ring-2 focus:ring-teal-500"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-slate-600 mb-1">Default Fare (ETB)</label>
                  <input
                    type="number"
                    required
                    placeholder="100"
                    value={newFare}
                    onChange={(e) => setNewFare(e.target.value)}
                    className="w-full text-xs p-2.5 border rounded-xl border-slate-300 focus:ring-2 focus:ring-teal-500"
                  />
                </div>
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-600 mb-1">Intermediate Stops (comma-separated)</label>
                <input
                  type="text"
                  placeholder="e.g. Bole Medhanealem, Atlas, 22 Mazoria"
                  value={newStops}
                  onChange={(e) => setNewStops(e.target.value)}
                  className="w-full text-xs p-2.5 border rounded-xl border-slate-300 focus:ring-2 focus:ring-teal-500"
                />
              </div>
              <div className="flex justify-end">
                <button
                  type="submit"
                  className="px-5 py-2 bg-teal-600 hover:bg-teal-500 text-white text-xs font-bold rounded-xl transition-all"
                >
                  Save Route Preset
                </button>
              </div>
            </form>
          )}

          {/* Route Grid */}
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            {routes.map((r) => (
              <div
                key={r.id}
                className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm hover:shadow-md transition-all flex flex-col justify-between space-y-4"
              >
                <div>
                  <div className="flex items-center justify-between">
                    <div className="text-xs font-bold text-slate-400 font-mono">{r.id}</div>
                    {r.isFavorite && (
                      <span className="flex items-center space-x-1 text-[11px] font-bold text-amber-500 bg-amber-50 px-2 py-0.5 rounded-full border border-amber-200">
                        <Star className="w-3 h-3 fill-amber-500" />
                        <span>Pinned</span>
                      </span>
                    )}
                  </div>
                  <h4 className="text-base font-bold text-slate-900 mt-2">{r.name}</h4>
                  <div className="text-xs text-slate-600 mt-1 flex items-center space-x-2">
                    <span>{r.startLocation}</span>
                    <ArrowRight className="w-3.5 h-3.5 text-slate-400" />
                    <span>{r.destination}</span>
                  </div>
                  {r.intermediateStops && r.intermediateStops.length > 0 && (
                    <div className="text-[11px] text-slate-400 mt-2">
                      Stops: {r.intermediateStops.join(' • ')}
                    </div>
                  )}
                  <div className="mt-3 flex items-center justify-between text-xs font-medium">
                    <span className="text-slate-500">Fare: ETB {((r.defaultFareCents || 0) / 100).toFixed(2)}</span>
                    <span className="text-teal-600 font-semibold">{r.tripsCount || 0} journeys logged</span>
                  </div>
                </div>

                <div className="pt-3 border-t border-slate-100 flex items-center justify-between">
                  <button
                    onClick={() => handleActivateRoute(r.id)}
                    className="w-full py-2 bg-slate-900 hover:bg-slate-800 text-teal-400 text-xs font-bold rounded-xl flex items-center justify-center space-x-2 transition-all shadow-sm"
                  >
                    <Play className="w-3.5 h-3.5 fill-teal-400" />
                    <span>Activate Journey</span>
                  </button>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* TAB 3: HISTORICAL COMPLETED JOURNEYS */}
      {activeTab === 'history' && (
        <div className="space-y-4">
          <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
            <div>
              <h3 className="text-lg font-bold text-slate-900">Completed Route & Journey Ledgers</h3>
              <p className="text-xs text-slate-500">Historical records of shared taxi runs and reconciled multi-passenger receipts</p>
            </div>

            <div className="relative">
              <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
              <input
                type="text"
                placeholder="Search by trip ID, route..."
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                className="pl-9 pr-4 py-2 text-sm bg-white border border-slate-200 rounded-xl focus:outline-none focus:ring-2 focus:ring-teal-500 w-64"
              />
            </div>
          </div>

          <div className="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden">
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm text-slate-600">
                <thead className="bg-slate-50 text-slate-500 uppercase text-[11px] font-semibold border-b border-slate-200 tracking-wider">
                  <tr>
                    <th className="px-6 py-3.5">Journey / Trip</th>
                    <th className="px-6 py-3.5">Route</th>
                    <th className="px-6 py-3.5">Telebirr Collections</th>
                    <th className="px-6 py-3.5">Cash</th>
                    <th className="px-6 py-3.5">Total Revenue</th>
                    <th className="px-6 py-3.5">Status</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {tripsHistory
                    .filter((t) => !search || JSON.stringify(t).toLowerCase().includes(search.toLowerCase()))
                    .map((trip) => {
                      const fs = trip.financialSummary;
                      const isShared = trip.tripSource === 'SHARED_MINIBUS';
                      return (
                        <tr key={trip.id} className="hover:bg-slate-50/70 transition-colors">
                          <td className="px-6 py-4 font-mono font-medium text-slate-900">
                            <div>{trip.id}</div>
                            <div className="text-[11px] text-slate-400 font-sans mt-0.5">
                              {isShared ? 'Shared Minibus' : (trip.passengerName ? `Pax: ${trip.passengerName}` : trip.tripSource)}
                            </div>
                          </td>
                          <td className="px-6 py-4">
                            <div className="flex items-center space-x-2 text-slate-900 font-medium">
                              <span>{trip.routeName || trip.pickupLocation}</span>
                              <ArrowRight className="w-3.5 h-3.5 text-slate-400 shrink-0" />
                              <span>{trip.routeDestination || trip.destinationLocation}</span>
                            </div>
                            <div className="text-xs text-slate-400 mt-0.5">
                              {trip.durationSeconds ? `Duration: ${Math.floor(trip.durationSeconds / 60)} mins` : 'Completed run'}
                            </div>
                          </td>
                          <td className="px-6 py-4">
                            <div className="font-bold text-teal-700">
                              ETB {fs?.digitalReceivedETB || ((trip.telebirrCollectionCents || 0) / 100).toFixed(2)}
                            </div>
                            <div className="text-[11px] text-slate-400">
                              {trip.telebirrTransactionCount ? `${trip.telebirrTransactionCount} transactions` : 'Digital'}
                            </div>
                          </td>
                          <td className="px-6 py-4 font-medium text-emerald-700">
                            ETB {fs?.cashReceivedETB || '0.00'}
                          </td>
                          <td className="px-6 py-4 font-black text-slate-900">
                            ETB {fs?.totalReceivedETB || (((trip.telebirrCollectionCents || 0) + (trip.cashCollectionCents || 0)) / 100).toFixed(2)}
                          </td>
                          <td className="px-6 py-4">
                            <span className="inline-flex items-center px-2.5 py-1 rounded-full text-xs font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200">
                              COMPLETED
                            </span>
                          </td>
                        </tr>
                      );
                    })}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
