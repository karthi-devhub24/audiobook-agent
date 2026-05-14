import { NavLink } from 'react-router-dom';
import { Library, BookOpen, Settings } from 'lucide-react';
import { clsx } from 'clsx';

interface Props {
  bookId?: string;
  onSettingsClick: () => void;
}

export function BottomNav({ bookId, onSettingsClick }: Props) {
  return (
    <nav className="fixed bottom-0 left-0 right-0 z-40 md:hidden bg-gray-900/95 border-t border-white/10 backdrop-blur-md">
      <div className="flex">
        <NavLink
          to="/"
          end
          className={({ isActive }) =>
            clsx(
              'flex-1 flex flex-col items-center gap-1 py-3 text-xs transition-colors',
              isActive ? 'text-amber-400' : 'text-gray-400 hover:text-gray-200'
            )
          }
        >
          <Library size={20} />
          Library
        </NavLink>

        {bookId && (
          <NavLink
            to={`/book/${bookId}`}
            className={({ isActive }) =>
              clsx(
                'flex-1 flex flex-col items-center gap-1 py-3 text-xs transition-colors',
                isActive ? 'text-amber-400' : 'text-gray-400 hover:text-gray-200'
              )
            }
          >
            <BookOpen size={20} />
            Reader
          </NavLink>
        )}

        <button
          className="flex-1 flex flex-col items-center gap-1 py-3 text-xs text-gray-400 hover:text-gray-200 transition-colors"
          onClick={onSettingsClick}
        >
          <Settings size={20} />
          Settings
        </button>
      </div>
    </nav>
  );
}
