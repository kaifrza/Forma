import React, { useRef, useState } from 'react';
import { Download, FolderOpen, Trash2, Upload, X } from 'lucide-react';
import type { PosterDocument } from '../types/poster';
import { CANVAS_FORMATS } from '../data/presets';
import { validateCustomDimensions } from '../utils/posterEngine';

interface CanvasSizeModalProps {
  isOpen: boolean;
  currentWidth: number;
  currentHeight: number;
  onClose: () => void;
  onApplySize: (width: number, height: number, label: string) => void;
}

export const CanvasSizeModal: React.FC<CanvasSizeModalProps> = ({
  isOpen,
  currentWidth,
  currentHeight,
  onClose,
  onApplySize,
}) => {
  const [customW, setCustomW] = useState(String(currentWidth));
  const [customH, setCustomH] = useState(String(currentHeight));
  const [error, setError] = useState<string | null>(null);

  if (!isOpen) return null;

  const handleCustomApply = (e: React.FormEvent) => {
    e.preventDefault();
    const w = Number(customW);
    const h = Number(customH);
    const check = validateCustomDimensions(w, h);
    if (!check.valid) {
      setError(check.error ?? 'Invalid dimensions.');
      return;
    }
    setError(null);
    onApplySize(Math.round(w), Math.round(h), 'Custom Format');
    onClose();
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="size-modal-title"
      className="fixed inset-0 z-50 bg-black/75 backdrop-blur-xs flex items-center justify-center p-4"
      onClick={onClose}
    >
      <div
        onClick={(e) => e.stopPropagation()}
        className="w-full max-w-xl bg-[#151820] border border-[#2A2F3D] rounded-xl shadow-2xl overflow-hidden"
      >
        <div className="px-6 py-4 border-b border-[#242834] flex items-center justify-between">
          <h2
            id="size-modal-title"
            className="text-base font-bold text-white"
            style={{ fontFamily: 'var(--font-display)' }}
          >
            Poster Canvas Format
          </h2>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close canvas size dialog"
            className="h-8 w-8 rounded-md text-[#9AA2B4] hover:text-white hover:bg-[#232836] flex items-center justify-center cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="p-6 space-y-5">
          <div className="grid grid-cols-2 sm:grid-cols-3 gap-2.5">
            {CANVAS_FORMATS.map((fmt) => {
              const active = fmt.width === currentWidth && fmt.height === currentHeight;
              return (
                <button
                  key={fmt.id}
                  type="button"
                  onClick={() => {
                    onApplySize(fmt.width, fmt.height, fmt.name);
                    onClose();
                  }}
                  className={`p-3 rounded-lg border text-left transition-colors cursor-pointer ${
                    active
                      ? 'bg-[#2563EB]/20 border-[#2563EB] text-white'
                      : 'bg-[#1A1D26] border-[#252833] hover:border-[#3A4054] text-[#D6DAE4]'
                  }`}
                >
                  <div className="text-xs font-semibold">{fmt.name}</div>
                  <div className="text-[11px] font-mono tabular-nums text-[#8E96A8] mt-1">
                    {fmt.width} × {fmt.height} · {fmt.ratioLabel}
                  </div>
                </button>
              );
            })}
          </div>

          <form onSubmit={handleCustomApply} className="pt-4 border-t border-[#242834] space-y-3">
            <h3 className="text-xs font-semibold text-[#D6DAE4]">Custom Dimensions (px)</h3>
            <div className="grid grid-cols-2 sm:grid-cols-3 gap-2.5 items-end">
              <label className="space-y-1">
                <span className="text-[11px] text-[#9AA2B4]">Width</span>
                <input
                  type="number"
                  value={customW}
                  onChange={(e) => setCustomW(e.target.value)}
                  className="w-full bg-[#1A1D26] border border-[#252833] focus:border-[#2563EB] rounded-md px-3 py-2 text-xs font-mono tabular-nums text-white outline-none"
                />
              </label>
              <label className="space-y-1">
                <span className="text-[11px] text-[#9AA2B4]">Height</span>
                <input
                  type="number"
                  value={customH}
                  onChange={(e) => setCustomH(e.target.value)}
                  className="w-full bg-[#1A1D26] border border-[#252833] focus:border-[#2563EB] rounded-md px-3 py-2 text-xs font-mono tabular-nums text-white outline-none"
                />
              </label>
              <button
                type="submit"
                className="h-9 px-4 rounded-md bg-[#2563EB] hover:bg-[#1D4ED8] text-white text-xs font-semibold cursor-pointer col-span-2 sm:col-span-1"
              >
                Apply Size
              </button>
            </div>
            {error && <p className="text-xs text-[#FCA5A5]">{error}</p>}
          </form>
        </div>
      </div>
    </div>
  );
};

interface ProjectsModalProps {
  isOpen: boolean;
  currentDoc: PosterDocument;
  savedProjects: PosterDocument[];
  onClose: () => void;
  onLoadProject: (doc: PosterDocument) => void;
  onDeleteProject: (id: string) => void;
  onImportProjectJson: (doc: PosterDocument) => void;
}

export const ProjectsModal: React.FC<ProjectsModalProps> = ({
  isOpen,
  currentDoc,
  savedProjects,
  onClose,
  onLoadProject,
  onDeleteProject,
  onImportProjectJson,
}) => {
  const fileRef = useRef<HTMLInputElement>(null);
  const [importError, setImportError] = useState<string | null>(null);

  if (!isOpen) return null;

  const handleExportJson = () => {
    const blob = new Blob([JSON.stringify(currentDoc, null, 2)], {
      type: 'application/json',
    });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `${(currentDoc.title || 'poster').toLowerCase().replace(/[^a-z0-9]+/g, '-')}.forma.json`;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    URL.revokeObjectURL(url);
  };

  const handleImportJson = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      try {
        const parsed = JSON.parse(String(reader.result)) as PosterDocument;
        if (!parsed.width || !parsed.height || !Array.isArray(parsed.layers)) {
          throw new Error('Invalid Forma project file.');
        }
        setImportError(null);
        onImportProjectJson(parsed);
        onClose();
      } catch {
        setImportError('Could not read file. Select a valid .forma.json project file.');
      }
    };
    reader.readAsText(file);
    e.target.value = '';
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="projects-modal-title"
      className="fixed inset-0 z-50 bg-black/75 backdrop-blur-xs flex items-center justify-center p-4"
      onClick={onClose}
    >
      <div
        onClick={(e) => e.stopPropagation()}
        className="w-full max-w-xl bg-[#151820] border border-[#2A2F3D] rounded-xl shadow-2xl overflow-hidden flex flex-col max-h-[85vh]"
      >
        <div className="px-6 py-4 border-b border-[#242834] flex items-center justify-between">
          <h2
            id="projects-modal-title"
            className="text-base font-bold text-white"
            style={{ fontFamily: 'var(--font-display)' }}
          >
            Saved Projects & Backup
          </h2>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close projects dialog"
            className="h-8 w-8 rounded-md text-[#9AA2B4] hover:text-white hover:bg-[#232836] flex items-center justify-center cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="p-6 space-y-5 overflow-y-auto studio-scroll">
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={handleExportJson}
              className="flex-1 min-w-[160px] py-2 px-3 rounded-md bg-[#1D212C] hover:bg-[#262B3A] border border-[#2D3242] text-xs font-medium text-[#E6E9F0] inline-flex items-center justify-center gap-2 cursor-pointer"
            >
              <Download className="w-3.5 h-3.5 text-[#60A5FA]" />
              <span>Export Editable Project (.json)</span>
            </button>
            <input
              ref={fileRef}
              type="file"
              accept=".json"
              onChange={handleImportJson}
              className="hidden"
            />
            <button
              type="button"
              onClick={() => fileRef.current?.click()}
              className="flex-1 min-w-[160px] py-2 px-3 rounded-md bg-[#1D212C] hover:bg-[#262B3A] border border-[#2D3242] text-xs font-medium text-[#E6E9F0] inline-flex items-center justify-center gap-2 cursor-pointer"
            >
              <Upload className="w-3.5 h-3.5 text-[#60A5FA]" />
              <span>Import Project (.json)</span>
            </button>
          </div>

          {importError && <p className="text-xs text-[#FCA5A5]">{importError}</p>}

          <div className="space-y-2.5">
            <h3 className="text-xs font-semibold text-[#A2AAB9]">
              Local Studio Library ({savedProjects.length})
            </h3>
            {savedProjects.length === 0 ? (
              <div className="py-10 text-center rounded-lg border border-dashed border-[#2A2F3D] text-xs text-[#8E96A8]">
                Click “Save” in the top bar to store snapshots of your posters here.
              </div>
            ) : (
              <div className="space-y-2">
                {savedProjects.map((proj) => (
                  <div
                    key={proj.id}
                    className="p-3 rounded-lg bg-[#1A1D26] border border-[#252833] flex items-center justify-between gap-3"
                  >
                    <div className="min-w-0">
                      <div className="text-xs font-semibold text-white truncate">{proj.title}</div>
                      <div className="text-[11px] font-mono tabular-nums text-[#8E96A8] mt-0.5">
                        {proj.width} × {proj.height} · {proj.layers.length} layers ·{' '}
                        {new Date(proj.updatedAt).toLocaleDateString()}
                      </div>
                    </div>
                    <div className="flex items-center gap-1.5 shrink-0">
                      <button
                        type="button"
                        onClick={() => {
                          onLoadProject(proj);
                          onClose();
                        }}
                        className="h-8 px-3 rounded bg-[#2563EB] hover:bg-[#1D4ED8] text-white text-xs font-medium inline-flex items-center gap-1.5 cursor-pointer"
                      >
                        <FolderOpen className="w-3.5 h-3.5" />
                        <span>Open</span>
                      </button>
                      <button
                        type="button"
                        onClick={() => onDeleteProject(proj.id)}
                        aria-label={`Delete saved project ${proj.title}`}
                        className="h-8 w-8 rounded text-[#C86D6D] hover:text-[#FCA5A5] hover:bg-[#3A1E24] inline-flex items-center justify-center cursor-pointer"
                      >
                        <Trash2 className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
};
