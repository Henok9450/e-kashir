'use client';

import React from 'react';

export default function BrandLogo({ size = 40 }: { size?: number }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 512 512"
      className="rounded-xl shrink-0 border border-slate-700/80 shadow-md"
      xmlns="http://www.w3.org/2000/svg"
      aria-label="e-ካሸር (e-Cashier) logo"
    >
      <defs>
        <linearGradient id="brandBgDark" x1="0%" y1="0%" x2="100%" y2="100%">
          <stop offset="0%" stopColor="#0B192C" />
          <stop offset="100%" stopColor="#07111E" />
        </linearGradient>
        <linearGradient id="brandGoldBlade" x1="0%" y1="0%" x2="100%" y2="100%">
          <stop offset="0%" stopColor="#FCE38A" />
          <stop offset="45%" stopColor="#D4AF37" />
          <stop offset="100%" stopColor="#9B7419" />
        </linearGradient>
        <linearGradient id="brandGoldFacet" x1="100%" y1="0%" x2="0%" y2="100%">
          <stop offset="0%" stopColor="#E5C158" />
          <stop offset="100%" stopColor="#8A6414" />
        </linearGradient>
        <linearGradient id="brandEmeraldBlade" x1="0%" y1="100%" x2="100%" y2="0%">
          <stop offset="0%" stopColor="#059669" />
          <stop offset="55%" stopColor="#00E676" />
          <stop offset="100%" stopColor="#D8FF45" />
        </linearGradient>
      </defs>
      <rect width="512" height="512" rx="112" fill="url(#brandBgDark)" />
      <path
        d="M 362 146 C 320 100, 248 88, 186 114 C 116 144, 80 220, 98 294 L 170 254 C 162 208, 186 164, 232 152 C 270 142, 310 154, 332 182 Z"
        fill="url(#brandGoldBlade)"
      />
      <path
        d="M 98 294 C 114 358, 166 406, 234 416 L 204 346 C 180 328, 172 292, 170 254 Z"
        fill="url(#brandGoldFacet)"
      />
      <path
        d="M 132 356 C 178 414, 258 432, 332 402 C 354 394, 372 380, 386 362 L 328 318 C 296 348, 244 356, 204 334 Z"
        fill="url(#brandGoldBlade)"
      />
      <path
        d="M 182 250 L 246 310 L 402 168 L 426 198 L 248 364 L 154 276 Z"
        fill="url(#brandEmeraldBlade)"
      />
    </svg>
  );
}
