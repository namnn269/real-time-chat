/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,ts,jsx,tsx}'],
  theme: {
    extend: {
      colors: {
        ink: '#17202a',
        canvas: '#f4f1ea',
        accent: '#ff6b4a',
        teal: '#1f8a78',
      },
    },
  },
  plugins: [],
}
