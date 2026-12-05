'use client';

import React, { useState } from 'react';
import { Globe } from 'lucide-react';
import BrandLogo from './BrandLogo';

export default function Header() {
  const [lang, setLang] = useState<'EN' | 'AM'>('EN');

  return (
    <header className="h-16 bg-white border-b border-slate-200 px-6 flex items-center justify-between sticky top-0 z-20">
      <div className="flex items-center space-x-3">
        <span className="inline-flex items-center px-2.5 py-1 rounded-full text-xs font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200">
          ● Live Sync
        </span>
        <span className="text-xs text-slate-500">Ethiopian Birr (ETB) Standard Minor Units</span>
      </div>

      <div className="flex items-center space-x-4">
        <button
          onClick={() => setLang(lang === 'EN' ? 'AM' : 'EN')}
          className="flex items-center space-x-1 px-3 py-1.5 text-xs font-medium text-slate-700 bg-slate-100 hover:bg-slate-200 rounded-lg transition-colors border border-slate-200"
          title="Toggle Language"
        >
          <Globe className="w-3.5 h-3.5 text-slate-500" />
          <span>{lang === 'EN' ? 'English (EN)' : 'አማርኛ (AM)'}</span>
        </button>

        <div className="flex items-center space-x-3 border-l pl-4 border-slate-200">
          <BrandLogo size={32} />
          <div className="hidden sm:block text-left">
            <div className="text-xs font-semibold text-slate-800">Owner / Admin</div>
            <div className="text-[11px] text-slate-500">e-ካሸር · e-Cashier</div>
          </div>
        </div>
      </div>
    </header>
  );
}
