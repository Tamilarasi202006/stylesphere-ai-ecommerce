/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,ts,jsx,tsx}'],
  theme: {
    extend: {
      colors: {
        primary: '#7C3AED',
        gold: '#D4AF37',
      },
      boxShadow: {
        soft: '0 4px 20px rgba(124, 58, 237, 0.08)',
      },
    },
  },
  plugins: [],
};
