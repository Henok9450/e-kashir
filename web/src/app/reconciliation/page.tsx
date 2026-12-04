'use client';

import React, { useState } from 'react';
import { 
  ArrowLeftRight, 
  CheckCircle2, 
  AlertCircle, 
  Sparkles, 
  Send, 
  Clock, 
  DollarSign, 
  FileText 
} from 'lucide-react';

export default function ReconciliationPage() {
  const [testSms, setTestSms] = useState(
    'Dear customer, you have received ETB 350.00 from ABEBE BIKILA (0911223344) on 16/11/2026 09:15:30. Transaction number is 5A9B8C7D. Your current balance is ETB 1,250.50. Thank you for using telebirr!',
  );
  const [parseResult, setParseResult] = useState<any>(null);
  const [isParsing, setIsParsing] = useState(false);

  const handleTestParse = async () => {
    setIsParsing(true);
    try {
      const res = await fetch('http://localhost:4000/api/v1/transactions/import', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          messageText: testSms,
          source: 'SMS_MANUAL_PASTE',
        }),
      });
      const data = await res.json();
      setParseResult(data);
    } catch (e) {
      console.error(e);
    } finally {
      setIsParsing(false);
    }
  };

  return (
    <div className="space-y-8 max-w-7xl mx-auto">
      <div>
        <h2 className="text-2xl font-bold text-slate-900 tracking-tight">
          Smart Reconciliation & Matching Engine
        </h2>
        <p className="text-sm text-slate-500">
          Algorithmic scoring, transparent matching criteria, and Telebirr SMS parsing
        </p>
      </div>

      {/* Matching Score Bands Explainer */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        <div className="p-4 rounded-xl bg-emerald-50 border border-emerald-200">
          <div className="flex items-center space-x-2 text-emerald-800 font-bold text-sm">
            <span className="w-2.5 h-2.5 rounded-full bg-emerald-500" />
            <span>Score 95 – 100: Strong Candidate</span>
          </div>
          <p className="text-xs text-emerald-700 mt-1 leading-relaxed">
            Exact amount match + completion timestamp within 15 minutes + matching passenger phone.
          </p>
        </div>

        <div className="p-4 rounded-xl bg-blue-50 border border-blue-200">
          <div className="flex items-center space-x-2 text-blue-800 font-bold text-sm">
            <span className="w-2.5 h-2.5 rounded-full bg-blue-500" />
            <span>Score 70 – 94: Review Recommended</span>
          </div>
          <p className="text-xs text-blue-700 mt-1 leading-relaxed">
            Valid partial payment or transaction within 1-3 hours of trip completion.
          </p>
        </div>

        <div className="p-4 rounded-xl bg-amber-50 border border-amber-200">
          <div className="flex items-center space-x-2 text-amber-800 font-bold text-sm">
            <span className="w-2.5 h-2.5 rounded-full bg-amber-500" />
            <span>Score Below 70: Manual Matching</span>
          </div>
          <p className="text-xs text-amber-700 mt-1 leading-relaxed">
            Unallocated amounts or delayed notifications requiring explicit driver confirmation.
          </p>
        </div>
      </div>

      {/* Interactive SMS Parser & Reconciliation Test Bench */}
      <div className="bg-white p-6 rounded-2xl border border-slate-200 shadow-sm space-y-4">
        <div className="flex items-center space-x-2 text-slate-900 font-bold">
          <Sparkles className="w-5 h-5 text-teal-600" />
          <h3>Interactive SMS Ingestion & Telebirr Parser Test Bench</h3>
        </div>
        <p className="text-xs text-slate-500">
          Simulate an imported Telebirr SMS to inspect regex extraction, idempotency duplicate detection, and matching scores.
        </p>

        <textarea
          rows={3}
          value={testSms}
          onChange={(e) => setTestSms(e.target.value)}
          className="w-full p-3 text-sm font-mono bg-slate-50 border border-slate-200 rounded-xl focus:outline-none focus:ring-2 focus:ring-teal-500"
          placeholder="Paste Telebirr or CBE SMS notification..."
        />

        <div className="flex items-center justify-between">
          <div className="flex gap-2">
            <button
              onClick={() =>
                setTestSms(
                  'ውድ ደንበኛችን፣ ከ አበበ ቢቂላ (0911223344) 350.00 ብር በ 16/11/2026 09:15:30 ደርሶዎታል። የግብይት ቁጥር 5A9B8C7D ነው። የቴሌብር አገልግሎትን ስለተጠቀሙ እናመሰግናለን!',
                )
              }
              className="px-2.5 py-1 text-xs bg-slate-100 hover:bg-slate-200 rounded-lg text-slate-700 border"
            >
              Load Amharic Telebirr Sample
            </button>
            <button
              onClick={() =>
                setTestSms(
                  'Dear Customer, ETB 500.00 transferred to your account from KEBEDE TADESSE (Txn Id: FT243219087) on 16/11/2026 11:05. CBE Mobile Banking.',
                )
              }
              className="px-2.5 py-1 text-xs bg-slate-100 hover:bg-slate-200 rounded-lg text-slate-700 border"
            >
              Load CBE Bank Sample
            </button>
          </div>

          <button
            onClick={handleTestParse}
            disabled={isParsing}
            className="px-4 py-2 rounded-xl bg-teal-600 hover:bg-teal-500 text-white font-medium text-sm flex items-center space-x-2 shadow-md transition-all disabled:opacity-50"
          >
            <span>{isParsing ? 'Parsing...' : 'Test Ingestion'}</span>
            <Send className="w-4 h-4" />
          </button>
        </div>

        {parseResult && (
          <div className="p-4 bg-slate-900 text-slate-100 rounded-xl space-y-3 font-mono text-xs overflow-x-auto">
            <div className="flex items-center justify-between border-b border-slate-800 pb-2">
              <span className="text-teal-400 font-bold">Parser Extraction Result</span>
              {parseResult.duplicateDetected ? (
                <span className="px-2 py-0.5 rounded bg-amber-900/60 text-amber-300 border border-amber-700">
                  Idempotent: Duplicate Detected
                </span>
              ) : (
                <span className="px-2 py-0.5 rounded bg-emerald-900/60 text-emerald-300 border border-emerald-700">
                  New Transaction Ingested
                </span>
              )}
            </div>
            <pre className="text-slate-300 leading-relaxed">
              {JSON.stringify(parseResult, null, 2)}
            </pre>
          </div>
        )}
      </div>

      {/* Reconciled Transaction Ledger */}
      <div className="bg-white rounded-2xl border border-slate-200 shadow-sm p-6 space-y-4">
        <h3 className="font-bold text-slate-900 text-base">Reconciled Telebirr Transactions</h3>
        <div className="space-y-3">
          <div className="p-4 rounded-xl border border-slate-200 bg-slate-50/50 flex flex-col md:flex-row md:items-center justify-between gap-4">
            <div className="space-y-1">
              <div className="flex items-center space-x-2">
                <span className="font-bold text-slate-900 text-sm">TX-5A9B8C7D2026</span>
                <span className="px-2 py-0.5 rounded text-[11px] font-semibold bg-teal-100 text-teal-800">
                  Telebirr Ref: 5A9B8C7D
                </span>
              </div>
              <div className="text-xs text-slate-500">
                Sender: KIDUS TILAHUN (0911556677) • 16/11/2026 09:15:30
              </div>
              <div className="text-xs text-emerald-700 font-medium">
                Allocated to Trip: TR-202611-0001 (ETB 300.00)
              </div>
            </div>

            <div className="text-right">
              <div className="text-lg font-bold text-slate-900">ETB 300.00</div>
              <div className="text-xs text-emerald-600 font-semibold flex items-center justify-end space-x-1">
                <CheckCircle2 className="w-3.5 h-3.5" />
                <span>Fully Reconciled</span>
              </div>
            </div>
          </div>

          <div className="p-4 rounded-xl border border-slate-200 bg-slate-50/50 flex flex-col md:flex-row md:items-center justify-between gap-4">
            <div className="space-y-1">
              <div className="flex items-center space-x-2">
                <span className="font-bold text-slate-900 text-sm">TX-CR8829102026</span>
                <span className="px-2 py-0.5 rounded text-[11px] font-semibold bg-teal-100 text-teal-800">
                  Telebirr Ref: CR882910
                </span>
              </div>
              <div className="text-xs text-slate-500">
                Sender: ALMAZ AYANA • 16/11/2026 10:10:00
              </div>
              <div className="text-xs text-emerald-700 font-medium">
                Allocated to Trip: TR-202611-0002 (ETB 350.00)
              </div>
            </div>

            <div className="text-right">
              <div className="text-lg font-bold text-slate-900">ETB 350.00</div>
              <div className="text-xs text-emerald-600 font-semibold flex items-center justify-end space-x-1">
                <CheckCircle2 className="w-3.5 h-3.5" />
                <span>Fully Reconciled</span>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
