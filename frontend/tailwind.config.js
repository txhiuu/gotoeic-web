/** @type {import('tailwindcss').Config} */
export default {
  content: [
    './index.html',
    './src/**/*.{js,ts,jsx,tsx}',
  ],
  theme: {
    extend: {
      fontFamily: {
        sans: ['"Be Vietnam Pro"', 'system-ui', '-apple-system', 'Segoe UI', 'Roboto', 'sans-serif'],
      },
      colors: {
        brand: {
          navy: '#16204f',
          ink: '#111936',
          muted: '#5c6580',
          bg: '#f5f6fb',
          yellow: '#ffc933',
          listening: '#0e9384',
          speaking: '#e5484d',
          reading: '#3e63dd',
          writing: '#d97706',
        },
      },
    },
  },
  plugins: [],
};
