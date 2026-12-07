'use client';

import React from 'react';
import Link from 'next/link';
import { usePathname } from 'next/navigation';
import { 
  CreditCard,
  LayoutDashboard,
  MessageSquareCode,
  ShieldCheck,
  Users
} from 'lucide-react';
import BrandLogo from './BrandLogo';

const navItems = [
  { name: 'Merchant Overview', href: '/', icon: LayoutDashboard },
  { name: 'Subscription Approvals', href: '/subscriptions', icon: CreditCard },
  { name: 'Merchants & Cashiers', href: '/drivers', icon: Users },
  { name: 'SMS Rules & Banks', href: '/sms-rules', icon: MessageSquareCode },
];

export default function Sidebar() {
  const pathname = usePathname();

  return (
    <aside className="w-64 bg-slate-900 text-slate-100 flex flex-col min-h-screen border-r border-slate-800">
      <div className="p-5 border-b border-slate-800 flex items-center space-x-3">
        <BrandLogo size={40} />
        <div>
          <h1 className="font-bold text-lg leading-tight tracking-tight text-white">e-ካሸር</h1>
          <p className="text-xs text-teal-400 font-medium">e-Cashier · Merchant Admin</p>
        </div>
      </div>

      <div className="px-4 py-3 bg-slate-800/40 border-b border-slate-800">
        <div className="text-xs text-slate-400">Console</div>
        <div className="text-sm font-semibold text-slate-200">Subscription &amp; Billing</div>
        <div className="text-[11px] text-teal-400 font-mono mt-0.5">Telebirr · Bank · Telegram</div>
      </div>

      <nav className="flex-1 px-3 py-4 space-y-1">
        {navItems.map((item) => {
          const Icon = item.icon;
          const isActive = pathname === item.href;
          return (
            <Link
              key={item.href}
              href={item.href}
              className={`flex items-center space-x-3 px-3 py-2.5 rounded-lg text-sm font-medium transition-colors ${
                isActive
                  ? 'bg-teal-500/10 text-teal-400 border border-teal-500/30'
                  : 'text-slate-300 hover:bg-slate-800 hover:text-white'
              }`}
            >
              <Icon className={`w-5 h-5 ${isActive ? 'text-teal-400' : 'text-slate-400'}`} />
              <span>{item.name}</span>
            </Link>
          );
        })}
      </nav>

      <div className="p-4 border-t border-slate-800 space-y-2">
        <div className="flex items-center space-x-2 text-xs text-slate-400">
          <ShieldCheck className="w-4 h-4 text-emerald-400" />
          <span>Admin Role Protected (ETB)</span>
        </div>
      </div>
    </aside>
  );
}
