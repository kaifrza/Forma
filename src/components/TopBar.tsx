import React from 'react';
import {
  Download,
  FolderOpen,
  Maximize2,
  Redo2,
  Undo2,
  Save,
} from 'lucide-react';
import { hapticTap } from '../utils/nativeBridge';

interface TopBarProps {
  title: string;
  width: number;
  height: number;
  canUndo: boolean;
  canRedo: boolean;
  savedCount: number;
  justSaved: boolean;
  onTitleChange: (title: string) => void;
  onUndo: () => void;
  onRedo: () => void;
  onSaveProject: () => void;
  onOpenSizeModal: () => void;
  onOpenProjectsModal: () => void;
  onOpenExportModal: () => void;
}

export const TopBar: React.FC<TopBarProps> = ({
  title,
  width,
  height,
  canUndo,
  canRedo,
  savedCount,
  justSaved,
  onTitleChange,
  onUndo,
  onRedo,
  onSaveProject,
  onOpenSizeModal,
  onOpenProjectsModal,
  onOpenExportModal,
}) => {
  return (
    <header className="shrink-0 bg-[#13161E]/95 backdrop-blur-md border-b border-[#242836] pt-safe z-30 select-none">
      <div className="h-[52px] lg:h-14 px-3 sm:px-4 lg:px-5 flex items-center justify-between gap-2 lg:gap-8">
        {/* Zone 1: Single-line Brand Wordmark (+ editable title on tablet/desktop) */}
        <div className="flex items-center gap-3 lg:gap-4 min-w-0 shrink-0">
          <span
            className="text-[15px] lg:text-lg font-bold tracking-tight text-[#F5F7FA] whitespace-nowrap shrink-0"
            style={{ fontFamily: 'var(--font-display)' }}
          >
            Forma Studio
          </span>
          <span className="hidden md:inline-block h-4 w-px bg-[#2A2E3B] shrink-0" aria-hidden="true" />
          <label className="hidden md:flex items-center min-w-0">
            <span className="sr-only">Poster Title</span>
            <input
              type="text"
              value={title}
              onChange={(e) => onTitleChange(e.target.value)}
              aria-label="Poster title"
              className="bg-transparent text-sm font-medium text-[#D6DAE4] hover:text-white focus:text-white focus:bg-[#1C1F28] px-2 py-1 rounded border border-transparent focus:border-[#2563EB] outline-none w-40 lg:w-56 truncate transition-colors"
              placeholder="Untitled Poster"
            />
          </label>
        </div>

        {/* Zone 2: Native 44px-touch Workspace Controls */}
        <nav
          aria-label="Workspace actions"
          className="flex items-center gap-0.5 sm:gap-1.5 md:gap-3 shrink-0"
        >
          <div className="flex items-center gap-0.5">
            <button
              type="button"
              onClick={() => {
                hapticTap();
                onUndo();
              }}
              disabled={!canUndo}
              aria-label="Undo"
              title="Undo (Ctrl+Z)"
              className="h-10 w-10 lg:h-9 lg:w-9 inline-flex items-center justify-center rounded-lg text-[#C6CBD8] hover:text-white hover:bg-[#1E222D] disabled:opacity-30 disabled:pointer-events-none native-press cursor-pointer focus-visible:outline-2 focus-visible:outline-[#2563EB]"
            >
              <Undo2 className="w-[18px] h-[18px] lg:w-4 lg:h-4" />
            </button>
            <button
              type="button"
              onClick={() => {
                hapticTap();
                onRedo();
              }}
              disabled={!canRedo}
              aria-label="Redo"
              title="Redo (Ctrl+Shift+Z)"
              className="h-10 w-10 lg:h-9 lg:w-9 inline-flex items-center justify-center rounded-lg text-[#C6CBD8] hover:text-white hover:bg-[#1E222D] disabled:opacity-30 disabled:pointer-events-none native-press cursor-pointer focus-visible:outline-2 focus-visible:outline-[#2563EB]"
            >
              <Redo2 className="w-[18px] h-[18px] lg:w-4 lg:h-4" />
            </button>
          </div>

          <span className="hidden md:inline-block h-4 w-px bg-[#2A2E3B]" aria-hidden="true" />

          <button
            type="button"
            onClick={() => {
              hapticTap();
              onOpenSizeModal();
            }}
            aria-label="Resize poster canvas"
            className="h-10 w-10 md:h-9 md:w-auto md:px-2.5 inline-flex items-center justify-center gap-1.5 text-xs font-medium text-[#C6CBD8] hover:text-white hover:bg-[#1E222D] rounded-lg native-press whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-[#2563EB]"
            title="Change Poster Canvas Size"
          >
            <Maximize2 className="w-4 h-4 md:w-3.5 md:h-3.5 text-[#8E96A8]" />
            <span className="hidden md:inline font-mono tabular-nums">
              {width} × {height}
            </span>
          </button>

          <button
            type="button"
            onClick={() => {
              hapticTap();
              onSaveProject();
            }}
            className="hidden sm:inline-flex items-center gap-1.5 h-9 px-2.5 text-xs font-medium text-[#C6CBD8] hover:text-white hover:bg-[#1E222D] rounded-lg native-press whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-[#2563EB]"
            title="Save Snapshot to My Projects"
          >
            <Save className="w-3.5 h-3.5 text-[#8E96A8]" />
            <span>{justSaved ? 'Saved' : 'Save'}</span>
          </button>

          <button
            type="button"
            onClick={() => {
              hapticTap();
              onOpenProjectsModal();
            }}
            aria-label="Saved projects"
            className="h-10 w-10 sm:h-9 sm:w-auto sm:px-2.5 inline-flex items-center justify-center gap-1.5 text-xs font-medium text-[#C6CBD8] hover:text-white hover:bg-[#1E222D] rounded-lg native-press whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-[#2563EB]"
            title="Open Saved Projects or Import JSON"
          >
            <FolderOpen className="w-4 h-4 sm:w-3.5 sm:h-3.5 text-[#8E96A8]" />
            <span className="hidden sm:inline">Projects</span>
            {savedCount > 0 && (
              <span className="text-[#8E96A8] font-mono tabular-nums hidden sm:inline">
                · {savedCount}
              </span>
            )}
          </button>
        </nav>

        {/* Zone 3: Single Primary Action */}
        <div className="flex items-center shrink-0">
          <button
            type="button"
            onClick={() => {
              hapticTap();
              onOpenExportModal();
            }}
            className="h-10 lg:h-9 px-3.5 lg:px-4 inline-flex items-center gap-1.5 lg:gap-2 rounded-xl lg:rounded-md bg-[#2563EB] hover:bg-[#1D4ED8] active:bg-[#1E40AF] text-white text-xs sm:text-sm font-semibold tracking-tight native-press whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#60A5FA]"
          >
            <Download className="w-4 h-4" />
            <span className="sm:hidden">Export</span>
            <span className="hidden sm:inline">Export Poster</span>
          </button>
        </div>
      </div>
    </header>
  );
};
