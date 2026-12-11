import React from 'react';
import {
  Download,
  FolderOpen,
  Maximize2,
  Redo2,
  Undo2,
  Save,
} from 'lucide-react';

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
    <header className="h-14 shrink-0 bg-[#14161C] border-b border-[#252833] px-4 lg:px-5 flex items-center justify-between gap-4 lg:gap-8 select-none z-30">
      {/* Zone 1: Single-line Brand Wordmark */}
      <div className="flex items-center gap-4 min-w-0 shrink-0">
        <span
          className="text-base lg:text-lg font-bold tracking-tight text-[#F5F7FA] whitespace-nowrap shrink-0"
          style={{ fontFamily: 'var(--font-display)' }}
        >
          Forma Studio
        </span>
        <span className="hidden sm:inline-block h-4 w-px bg-[#2A2E3B] shrink-0" aria-hidden="true" />
        <label className="hidden sm:flex items-center min-w-0">
          <span className="sr-only">Poster Title</span>
          <input
            type="text"
            value={title}
            onChange={(e) => onTitleChange(e.target.value)}
            aria-label="Poster title"
            className="bg-transparent text-sm font-medium text-[#D6DAE4] hover:text-white focus:text-white focus:bg-[#1C1F28] px-2 py-1 rounded border border-transparent focus:border-[#2563EB] outline-none w-36 md:w-48 lg:w-56 truncate transition-colors"
            placeholder="Untitled Poster"
          />
        </label>
      </div>

      {/* Zone 2: Concise Single-Line Studio Controls */}
      <nav
        aria-label="Workspace actions"
        className="flex items-center gap-1.5 sm:gap-2 md:gap-4 shrink-0"
      >
        <div className="flex items-center gap-1">
          <button
            type="button"
            onClick={onUndo}
            disabled={!canUndo}
            aria-label="Undo"
            title="Undo (Ctrl+Z)"
            className="h-9 w-9 inline-flex items-center justify-center rounded-md text-[#C6CBD8] hover:text-white hover:bg-[#1E222D] disabled:opacity-35 disabled:pointer-events-none transition-colors focus-visible:outline-2 focus-visible:outline-[#2563EB]"
          >
            <Undo2 className="w-4 h-4" />
          </button>
          <button
            type="button"
            onClick={onRedo}
            disabled={!canRedo}
            aria-label="Redo"
            title="Redo (Ctrl+Shift+Z)"
            className="h-9 w-9 inline-flex items-center justify-center rounded-md text-[#C6CBD8] hover:text-white hover:bg-[#1E222D] disabled:opacity-35 disabled:pointer-events-none transition-colors focus-visible:outline-2 focus-visible:outline-[#2563EB]"
          >
            <Redo2 className="w-4 h-4" />
          </button>
        </div>

        <span className="hidden md:inline-block h-4 w-px bg-[#2A2E3B]" aria-hidden="true" />

        <button
          type="button"
          onClick={onOpenSizeModal}
          className="hidden md:inline-flex items-center gap-1.5 px-2.5 py-1.5 text-xs font-medium text-[#C6CBD8] hover:text-white hover:bg-[#1E222D] rounded-md transition-colors whitespace-nowrap shrink-0 focus-visible:outline-2 focus-visible:outline-[#2563EB]"
          title="Change Poster Canvas Size"
        >
          <Maximize2 className="w-3.5 h-3.5 text-[#8E96A8]" />
          <span className="font-mono tabular-nums">
            {width} × {height}
          </span>
        </button>

        <button
          type="button"
          onClick={onSaveProject}
          className="hidden sm:inline-flex items-center gap-1.5 px-2.5 py-1.5 text-xs font-medium text-[#C6CBD8] hover:text-white hover:bg-[#1E222D] rounded-md transition-colors whitespace-nowrap shrink-0 focus-visible:outline-2 focus-visible:outline-[#2563EB]"
          title="Save Snapshot to My Projects"
        >
          <Save className="w-3.5 h-3.5 text-[#8E96A8]" />
          <span>{justSaved ? 'Saved' : 'Save'}</span>
        </button>

        <button
          type="button"
          onClick={onOpenProjectsModal}
          className="inline-flex items-center gap-1.5 px-2.5 py-1.5 text-xs font-medium text-[#C6CBD8] hover:text-white hover:bg-[#1E222D] rounded-md transition-colors whitespace-nowrap shrink-0 focus-visible:outline-2 focus-visible:outline-[#2563EB]"
          title="Open Saved Projects or Import JSON"
        >
          <FolderOpen className="w-3.5 h-3.5 text-[#8E96A8]" />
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
          onClick={onOpenExportModal}
          className="h-9 px-3.5 sm:px-4 inline-flex items-center gap-2 rounded-md bg-[#2563EB] hover:bg-[#1D4ED8] active:bg-[#1E40AF] text-white text-xs sm:text-sm font-semibold tracking-tight transition-colors whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#60A5FA]"
        >
          <Download className="w-4 h-4" />
          <span>Export Poster</span>
        </button>
      </div>
    </header>
  );
};
