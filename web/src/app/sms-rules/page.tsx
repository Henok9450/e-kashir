'use client';

import React, { useCallback, useEffect, useState } from 'react';
import {
  CheckCircle2,
  FlaskConical,
  MessageSquareCode,
  PlusCircle,
  RefreshCw,
  Trash2,
  XCircle,
} from 'lucide-react';
import { fetchApi } from '../../lib/api';
import AdminLoginCard from '../../components/AdminLoginCard';

interface GlobalSmsRule {
  id: string;
  provider: string;
  direction: 'CREDIT' | 'DEBIT';
  priority: number;
  sender_patterns: string[];
  body_must_contain: string[];
  body_must_not_contain: string[];
  amount_regex: string;
  reference_regex: string;
  counterparty_regex: string;
  fee_regex: string;
  vat_regex: string;
  balance_regex: string;
  enabled: boolean;
  updated_at_ms: number;
}

const DEFAULT_AMOUNT_REGEX = '(?i)(?:credited|received|paid|transferred|ETB|Birr)\\s*(?:with|of|is|:)?\\s*(?:ETB|Birr)?\\s*([0-9,]+(?:\\.[0-9]{1,2})?)';
const DEFAULT_REF_REGEX = '(?i)(?:ref(?:erence)?|txn|transaction\\s*(?:id|no|number))\\s*(?:is|:|#)?\\s*([-_A-Za-z0-9]+)';
const DEFAULT_CP_REGEX = '(?i)(?:from|by|to)\\s+([A-Za-z0-9\\u1200-\\u137F.\\s&-]+?)(?:\\s+on|\\s+at|\\.|,|$)';
const DEFAULT_BAL_REGEX = '(?i)(?:current\\s+balance|new\\s+balance|balance)\\s*(?:is|:)?\\s*(?:ETB|Birr)?\\s*([0-9,]+(?:\\.[0-9]{1,2})?)';

export default function SmsRulesAdminPage() {
  const [hasToken, setHasToken] = useState(false);
  const [rules, setRules] = useState<GlobalSmsRule[]>([]);
  const [loading, setLoading] = useState(false);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  // Form state
  const [editingId, setEditingId] = useState('');
  const [provider, setProvider] = useState('');
  const [direction, setDirection] = useState<'CREDIT' | 'DEBIT'>('CREDIT');
  const [priority, setPriority] = useState('95');
  const [senderPatterns, setSenderPatterns] = useState('');
  const [bodyMustContain, setBodyMustContain] = useState('');
  const [bodyMustNotContain, setBodyMustNotContain] = useState('otp, verification code');
  const [amountRegex, setAmountRegex] = useState(DEFAULT_AMOUNT_REGEX);
  const [referenceRegex, setReferenceRegex] = useState(DEFAULT_REF_REGEX);
  const [counterpartyRegex, setCounterpartyRegex] = useState(DEFAULT_CP_REGEX);
  const [balanceRegex, setBalanceRegex] = useState(DEFAULT_BAL_REGEX);

  // Tester state
  const [sampleSender, setSampleSender] = useState('');
  const [sampleSms, setSampleSms] = useState('');
  const [testResult, setTestResult] = useState<any>(null);

  const loadRules = useCallback(async () => {
    setLoading(true);
    setErrorMsg(null);
    try {
      const data = await fetchApi('/sms-rules/admin');
      setRules(data.rules || []);
    } catch (err: any) {
      setErrorMsg(err.message || 'Failed to load SMS rules');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    const t = typeof window !== 'undefined' ? localStorage.getItem('e-Cashier_token') : null;
    if (t) {
      setHasToken(true);
      loadRules();
    }
  }, [loadRules]);

  const splitCsv = (val: string) =>
    val.split(',').map((s) => s.trim()).filter(Boolean);

  const buildRulePayload = () => ({
    id: editingId || undefined,
    provider: provider.trim(),
    direction,
    priority: Number(priority) || 95,
    sender_patterns: splitCsv(senderPatterns),
    body_must_contain: splitCsv(bodyMustContain),
    body_must_not_contain: splitCsv(bodyMustNotContain),
    amount_regex: amountRegex.trim(),
    reference_regex: referenceRegex.trim(),
    counterparty_regex: counterpartyRegex.trim(),
    balance_regex: balanceRegex.trim(),
    enabled: true,
  });

  const handleTest = async () => {
    setErrorMsg(null);
    setTestResult(null);
    try {
      const res = await fetchApi('/sms-rules/admin/test', {
        method: 'POST',
        body: JSON.stringify({
          rule: buildRulePayload(),
          sampleSender: sampleSender.trim(),
          sampleSms,
        }),
      });
      setTestResult(res);
    } catch (err: any) {
      setErrorMsg(err.message || 'Test failed');
    }
  };

  const handlePublish = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    setStatusMsg(null);
    try {
      const res = await fetchApi('/sms-rules/admin', {
        method: 'POST',
        body: JSON.stringify(buildRulePayload()),
      });
      setStatusMsg(`Published "${res.rule?.provider}" (${res.rule?.direction}) — Android apps will sync automatically.`);
      setEditingId('');
      setProvider('');
      setSenderPatterns('');
      setBodyMustContain('');
      loadRules();
    } catch (err: any) {
      setErrorMsg(err.message || 'Failed to publish rule');
    }
  };

  const handleToggle = async (r: GlobalSmsRule) => {
    try {
      await fetchApi('/sms-rules/admin', {
        method: 'POST',
        body: JSON.stringify({ ...r, enabled: !r.enabled }),
      });
      loadRules();
    } catch (err: any) {
      setErrorMsg(err.message);
    }
  };

  const handleDelete = async (id: string) => {
    try {
      await fetchApi(`/sms-rules/admin/${encodeURIComponent(id)}`, { method: 'DELETE' });
      loadRules();
    } catch (err: any) {
      setErrorMsg(err.message);
    }
  };

  const handleEdit = (r: GlobalSmsRule) => {
    setEditingId(r.id);
    setProvider(r.provider);
    setDirection(r.direction);
    setPriority(String(r.priority));
    setSenderPatterns((r.sender_patterns || []).join(', '));
    setBodyMustContain((r.body_must_contain || []).join(', '));
    setBodyMustNotContain((r.body_must_not_contain || []).join(', '));
    setAmountRegex(r.amount_regex || DEFAULT_AMOUNT_REGEX);
    setReferenceRegex(r.reference_regex || DEFAULT_REF_REGEX);
    setCounterpartyRegex(r.counterparty_regex || DEFAULT_CP_REGEX);
    setBalanceRegex(r.balance_regex || DEFAULT_BAL_REGEX);
  };

  if (!hasToken) {
    return (
      <div className="p-8 max-w-md mx-auto">
        <AdminLoginCard onSuccess={() => { setHasToken(true); loadRules(); }} />
      </div>
    );
  }

  return (
    <div className="p-6 space-y-6 max-w-6xl mx-auto">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold text-slate-900 flex items-center gap-2">
            <MessageSquareCode className="w-6 h-6 text-teal-600" />
            Financial Organizations &amp; SMS Structure Rules
          </h1>
          <p className="text-sm text-slate-600 mt-1">
            Push new Ethiopian bank/wallet names and SMS parsing templates directly to all Android apps without requiring an APK update.
          </p>
        </div>
        <button
          onClick={loadRules}
          className="inline-flex items-center gap-2 px-3 py-2 rounded-lg border border-slate-300 bg-white text-sm font-medium text-slate-700 hover:bg-slate-50"
        >
          <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} />
          Refresh
        </button>
      </div>

      {statusMsg && (
        <div className="p-3 rounded-lg bg-emerald-50 border border-emerald-200 text-emerald-800 text-sm flex items-center gap-2">
          <CheckCircle2 className="w-4 h-4 shrink-0" />
          {statusMsg}
        </div>
      )}
      {errorMsg && (
        <div className="p-3 rounded-lg bg-red-50 border border-red-200 text-red-800 text-sm flex items-center gap-2">
          <XCircle className="w-4 h-4 shrink-0" />
          {errorMsg}
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Form: Define Organization & SMS Structure */}
        <form onSubmit={handlePublish} className="bg-white rounded-xl border border-slate-200 p-5 space-y-4 shadow-sm">
          <div className="flex items-center justify-between">
            <h2 className="font-semibold text-slate-900 flex items-center gap-2">
              <PlusCircle className="w-5 h-5 text-teal-600" />
              {editingId ? `Editing Rule: ${editingId}` : 'Add Financial Organization Rule'}
            </h2>
            {editingId && (
              <button type="button" onClick={() => setEditingId('')} className="text-xs text-slate-500 underline">
                Cancel Edit
              </button>
            )}
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <div className="sm:col-span-2">
              <label className="block text-xs font-medium text-slate-700 mb-1">Financial Organization Name *</label>
              <input
                required
                value={provider}
                onChange={(e) => setProvider(e.target.value)}
                placeholder="e.g. Awash Bank, M-Pesa, Coop Bank"
                className="w-full px-3 py-2 rounded-lg border border-slate-300 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700 mb-1">Direction *</label>
              <select
                value={direction}
                onChange={(e) => setDirection(e.target.value as 'CREDIT' | 'DEBIT')}
                className="w-full px-3 py-2 rounded-lg border border-slate-300 text-sm bg-white"
              >
                <option value="CREDIT">CREDIT (Incoming)</option>
                <option value="DEBIT">DEBIT (Outgoing)</option>
              </select>
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-medium text-slate-700 mb-1">SMS Sender IDs (comma-separated)</label>
              <input
                value={senderPatterns}
                onChange={(e) => setSenderPatterns(e.target.value)}
                placeholder="e.g. AwashBank, Awash, 8222"
                className="w-full px-3 py-2 rounded-lg border border-slate-300 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700 mb-1">Priority</label>
              <input
                type="number"
                value={priority}
                onChange={(e) => setPriority(e.target.value)}
                className="w-full px-3 py-2 rounded-lg border border-slate-300 text-sm"
              />
            </div>
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-700 mb-1">Required Body Keywords (comma-separated, | for OR)</label>
            <input
              value={bodyMustContain}
              onChange={(e) => setBodyMustContain(e.target.value)}
              placeholder="e.g. credited|deposited, ETB|Birr"
              className="w-full px-3 py-2 rounded-lg border border-slate-300 text-sm"
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-700 mb-1">Excluded Keywords (comma-separated)</label>
            <input
              value={bodyMustNotContain}
              onChange={(e) => setBodyMustNotContain(e.target.value)}
              className="w-full px-3 py-2 rounded-lg border border-slate-300 text-sm"
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-700 mb-1">Amount Regex *</label>
            <input
              required
              value={amountRegex}
              onChange={(e) => setAmountRegex(e.target.value)}
              className="w-full px-3 py-2 rounded-lg border border-slate-300 text-xs font-mono"
            />
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-medium text-slate-700 mb-1">Reference Regex</label>
              <input
                value={referenceRegex}
                onChange={(e) => setReferenceRegex(e.target.value)}
                className="w-full px-3 py-2 rounded-lg border border-slate-300 text-xs font-mono"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700 mb-1">Counterparty Regex</label>
              <input
                value={counterpartyRegex}
                onChange={(e) => setCounterpartyRegex(e.target.value)}
                className="w-full px-3 py-2 rounded-lg border border-slate-300 text-xs font-mono"
              />
            </div>
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-700 mb-1">Balance Regex</label>
            <input
              value={balanceRegex}
              onChange={(e) => setBalanceRegex(e.target.value)}
              className="w-full px-3 py-2 rounded-lg border border-slate-300 text-xs font-mono"
            />
          </div>

          <button
            type="submit"
            className="w-full py-2.5 px-4 rounded-lg bg-teal-600 hover:bg-teal-700 text-white font-semibold text-sm"
          >
            Publish Rule to All Android Apps
          </button>
        </form>

        {/* Live Sample SMS Tester */}
        <div className="bg-white rounded-xl border border-slate-200 p-5 space-y-4 shadow-sm">
          <h2 className="font-semibold text-slate-900 flex items-center gap-2">
            <FlaskConical className="w-5 h-5 text-amber-600" />
            Test SMS Structure Before Publishing
          </h2>
          <div>
            <label className="block text-xs font-medium text-slate-700 mb-1">Sample Sender ID (optional)</label>
            <input
              value={sampleSender}
              onChange={(e) => setSampleSender(e.target.value)}
              placeholder="e.g. AwashBank"
              className="w-full px-3 py-2 rounded-lg border border-slate-300 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-700 mb-1">Paste Sample Bank / Wallet SMS</label>
            <textarea
              rows={5}
              value={sampleSms}
              onChange={(e) => setSampleSms(e.target.value)}
              placeholder="Dear Customer, your account 1000***45 has been credited with ETB 1,250.00 from Abebe Kebede on 07-12-2026. Ref: FT26341ABCD. Current balance is ETB 15,400.00."
              className="w-full px-3 py-2 rounded-lg border border-slate-300 text-sm"
            />
          </div>
          <button
            type="button"
            onClick={handleTest}
            className="w-full py-2 px-4 rounded-lg bg-slate-900 hover:bg-slate-800 text-white font-medium text-sm"
          >
            Run Dry-Run Test
          </button>

          {testResult && (
            <div className={`p-4 rounded-lg border text-sm ${testResult.matched ? 'bg-emerald-50 border-emerald-200 text-emerald-900' : 'bg-amber-50 border-amber-200 text-amber-900'}`}>
              {testResult.matched ? (
                <div className="space-y-1">
                  <div className="font-semibold">Matched: {testResult.provider} ({testResult.direction})</div>
                  <div>Amount: <strong>{testResult.amount} ETB</strong></div>
                  <div>Reference: <code>{testResult.reference || '—'}</code></div>
                  <div>Counterparty: {testResult.counterparty || '—'}</div>
                  <div>Balance After: {testResult.balance || '—'}</div>
                </div>
              ) : (
                <div>Not Matched: {testResult.reason}</div>
              )}
            </div>
          )}
        </div>
      </div>

      {/* Published Rules Table */}
      <div className="bg-white rounded-xl border border-slate-200 p-5 shadow-sm">
        <h2 className="font-semibold text-slate-900 mb-3">Published Global Rules ({rules.length})</h2>
        {rules.length === 0 ? (
          <p className="text-sm text-slate-500">No admin-pushed rules yet. Android devices currently use the built-in default rules.</p>
        ) : (
          <div className="divide-y divide-slate-100">
            {rules.map((r) => (
              <div key={r.id} className="py-3 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                <div>
                  <div className="flex items-center gap-2">
                    <span className="font-semibold text-slate-900">{r.provider}</span>
                    <span className={`text-xs px-2 py-0.5 rounded-full font-medium ${r.direction === 'CREDIT' ? 'bg-emerald-100 text-emerald-800' : 'bg-rose-100 text-rose-800'}`}>
                      {r.direction}
                    </span>
                    <span className={`text-xs px-2 py-0.5 rounded-full ${r.enabled ? 'bg-teal-100 text-teal-800' : 'bg-slate-200 text-slate-600'}`}>
                      {r.enabled ? 'ACTIVE' : 'PAUSED'}
                    </span>
                  </div>
                  <div className="text-xs text-slate-500 mt-1">
                    Senders: {(r.sender_patterns || []).join(', ') || 'Any'} · Keywords: {(r.body_must_contain || []).join(', ') || 'None'}
                  </div>
                </div>
                <div className="flex items-center gap-2">
                  <button onClick={() => handleEdit(r)} className="px-2.5 py-1 text-xs rounded border border-slate-300 hover:bg-slate-50">
                    Edit
                  </button>
                  <button onClick={() => handleToggle(r)} className="px-2.5 py-1 text-xs rounded border border-slate-300 hover:bg-slate-50">
                    {r.enabled ? 'Pause' : 'Enable'}
                  </button>
                  <button onClick={() => handleDelete(r.id)} className="p-1.5 text-rose-600 hover:bg-rose-50 rounded">
                    <Trash2 className="w-4 h-4" />
                  </button>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
