import type { Config } from 'tailwindcss';

// Tokens da referência visual ("Paleta e tipografia"). Contraste AA em texto e botões.
const config: Config = {
  content: ['./src/**/*.{ts,tsx}'],
  theme: {
    extend: {
      colors: {
        primary: { DEFAULT: '#0F766E', dark: '#0B5C56', deep: '#08463F', light: '#DCF3EF', soft: '#A3D5CF' },
        ink: '#14211F',
        muted: '#5B6B68',
        canvas: '#F7F8F7',
        line: '#E2E8E6',
        warn: { bg: '#FFF4E5', ink: '#7A3E00', line: '#F6CD92' },
        danger: { DEFAULT: '#B42318', bg: '#FEF0EE' },
      },
      fontFamily: { sans: ['"Inter Variable"', 'Inter', 'system-ui', 'sans-serif'] },
      borderRadius: { card: '20px', field: '14px', btn: '16px' },
      boxShadow: {
        card: '0 1px 2px rgba(20,33,31,.04), 0 8px 24px -12px rgba(20,33,31,.10)',
        hero: '0 2px 4px rgba(8,70,63,.12), 0 24px 40px -20px rgba(15,118,110,.55)',
        fab: '0 8px 20px -6px rgba(15,118,110,.6)',
      },
      keyframes: {
        rise: { from: { opacity: '0', transform: 'translateY(8px)' }, to: { opacity: '1', transform: 'none' } },
        shimmer: { '100%': { transform: 'translateX(100%)' } },
      },
      animation: { rise: 'rise .45s cubic-bezier(.2,.7,.2,1) both' },
    },
  },
  plugins: [],
};
export default config;
