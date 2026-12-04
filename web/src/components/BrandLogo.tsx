'use client';

import React from 'react';

export default function BrandLogo({ size = 40 }: { size?: number }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 120 120"
      className="rounded-xl shrink-0 border border-slate-700/80 shadow-md"
      xmlns="http://www.w3.org/2000/svg"
      aria-label="e-ካሸር logo"
    >
      <rect width="120" height="120" fill="#071522" />
      <path d="M84 30 A14 14 0 0 1 94 40" fill="none" stroke="#D8FF45" strokeWidth="3.6" strokeLinecap="round" />
      <path d="M86 22 A22 22 0 0 1 102 38" fill="none" stroke="#A8CC33" strokeWidth="3.4" strokeLinecap="round" />
      <rect x="46" y="25" width="28" height="7" rx="3" fill="#F59E0B" />
      <path d="M30 46 C30 37 36 33 44 33 L76 33 C84 33 90 37 90 46 L92 62 L28 62 Z" fill="#F8FAFC" />
      <path d="M35 46 C35 41 39 39 44 39 L76 39 C81 39 85 41 85 46 L86 57 L34 57 Z" fill="#0F2942" />
      <path d="M40 42 L52 42 L45 54 L38 54 Z" fill="#1A4971" />
      <path d="M27 62 L93 62 L93 81 C93 85 90 88 86 88 L34 88 C30 88 27 85 27 81 Z" fill="#1D6FD8" />
      <rect x="27" y="62" width="66" height="4" fill="#F97316" />
      <rect x="33" y="71" width="11" height="7" rx="3.5" fill="#D8FF45" />
      <rect x="76" y="71" width="11" height="7" rx="3.5" fill="#D8FF45" />
      <rect x="50" y="72" width="20" height="2.5" rx="1.2" fill="#0A1E32" opacity="0.65" />
      <rect x="52" y="77" width="16" height="2.5" rx="1.2" fill="#0A1E32" opacity="0.65" />
      <rect x="33" y="88" width="12" height="7" rx="3" fill="#020617" />
      <rect x="75" y="88" width="12" height="7" rx="3" fill="#020617" />
      <circle cx="88" cy="84" r="12" fill="#10B981" stroke="#071522" strokeWidth="3" />
      <path
        d="M83 84 L86.5 87.5 L93.5 80.5"
        fill="none"
        stroke="#FFFFFF"
        strokeWidth="2.8"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}
