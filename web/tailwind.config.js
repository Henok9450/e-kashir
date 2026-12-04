/** @type {import('tailwindcss').Config} */
module.exports = {
  content: [
    './src/pages/**/*.{js,ts,jsx,tsx,mdx}',
    './src/components/**/*.{js,ts,jsx,tsx,mdx}',
    './src/app/**/*.{js,ts,jsx,tsx,mdx}',
  ],
  theme: {
    extend: {
      colors: {
        brand: {
          navy: '#0F172A',
          blue: '#1E3A8A',
          teal: '#0D9488',
          green: '#10B981',
          amber: '#F59E0B',
          red: '#EF4444',
          surface: '#F8FAFC',
        },
      },
    },
  },
  plugins: [],
}
