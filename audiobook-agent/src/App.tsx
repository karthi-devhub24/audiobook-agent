import { HashRouter, Routes, Route } from 'react-router-dom';
import { useEffect } from 'react';
import { useUIStore } from '@/store/uiStore';
import { usePlayerStore } from '@/store/playerStore';
import { Library } from '@/pages/Library';
import { Book } from '@/pages/Book';
import { BottomNav } from '@/components/layout/BottomNav';
import { useSettingsStore } from './store/settingsStore';

function AppInner() {
  const { theme, setSettingsOpen } = useUIStore();
  const player = usePlayerStore();

  useEffect(() => {
    const root = document.documentElement;
    if (theme === 'dark') {
      root.classList.add('dark');
      document.body.style.backgroundColor = '#0f0f0f';
      document.body.style.color = '#e5e5e5';
    } else {
      root.classList.remove('dark');
      document.body.style.backgroundColor = '#fafaf9';
      document.body.style.color = '#1a1a1a';
    }
  }, [theme]);

  return (
    <div className={`min-h-screen flex flex-col ${theme === 'dark' ? 'bg-[#0f0f0f] text-gray-100' : 'bg-[#fafaf9] text-gray-900'}`}>
      <Routes>
        <Route path="/" element={<Library />} />
        <Route path="/book/:id" element={<Book />} />
      </Routes>
      <BottomNav bookId={player.bookId ?? undefined} onSettingsClick={() => setSettingsOpen(true)} />
    </div>
  );
}

export default function App() {
  return (
    <HashRouter>
      <AppInner />
    </HashRouter>
  );
}
