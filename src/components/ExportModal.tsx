import React, { useEffect, useMemo, useState } from 'react';
import { Check, Download, Loader2, Printer, X } from 'lucide-react';
import type { ExportFormat, ExportSettings, PosterDocument } from '../types/poster';
import { calculateExportMetadata } from '../utils/posterEngine';
import { renderPosterToCanvas, triggerPosterDownload } from '../utils/exportEngine';

interface ExportModalProps {
  isOpen: boolean;
  doc: PosterDocument;
  onClose: () => void;
}

export const ExportModal: React.FC<ExportModalProps> = ({ isOpen, doc, onClose }) => {
  const [settings, setSettings] = useState<ExportSettings>({
    format: 'png',
    scale: 3,
    quality: 0.96,
    includeCropMarks: false,
    bleedPx: 36,
    transparentBackground: false,
  });
  const [previewUrl, setPreviewUrl] = useState<string>('');
  const [isRenderingPreview, setIsRenderingPreview] = useState(false);
  const [isExporting, setIsExporting] = useState(false);
  const [exportedFile, setExportedFile] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const meta = useMemo(
    () => calculateExportMetadata(doc.width, doc.height, settings),
    [doc.width, doc.height, settings]
  );

  useEffect(() => {
    if (!isOpen) return;
    let cancelled = false;
    setExportedFile(null);
    setErrorMsg(null);
    setIsRenderingPreview(true);

    renderPosterToCanvas(doc, { ...settings, scale: 1 })
      .then((canvas) => {
        if (!cancelled) {
          setPreviewUrl(canvas.toDataURL('image/png'));
          setIsRenderingPreview(false);
        }
      })
      .catch(() => {
        if (!cancelled) {
          setIsRenderingPreview(false);
        }
      });

    return () => {
      cancelled = true;
    };
  }, [isOpen, doc, settings.includeCropMarks, settings.transparentBackground, settings.format]);

  if (!isOpen) return null;

  const handleDownload = async () => {
    setIsExporting(true);
    setErrorMsg(null);
    try {
      const result = await triggerPosterDownload(doc, settings);
      setExportedFile(result.filename);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Export failed. Please try again.');
    } finally {
      setIsExporting(false);
    }
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="export-modal-title"
      className="fixed inset-0 z-50 bg-black/75 backdrop-blur-xs flex items-center justify-center p-4"
      onClick={onClose}
    >
      <div
        onClick={(e) => e.stopPropagation()}
        className="w-full max-w-3xl bg-[#151820] border border-[#2A2F3D] rounded-xl shadow-2xl overflow-hidden flex flex-col max-h-[90vh]"
      >
        <div className="px-6 py-4 border-b border-[#242834] flex items-center justify-between">
          <div>
            <h2
              id="export-modal-title"
              className="text-base font-bold text-white tracking-tight"
              style={{ fontFamily: 'var(--font-display)' }}
            >
              Export High-Resolution Poster
            </h2>
            <p className="text-xs text-[#9AA2B4] mt-0.5 font-mono tabular-nums">
              {meta.pixelWidth} × {meta.pixelHeight} px · {meta.dpiLabel} · {meta.printSizeInches} ·{' '}
              {meta.megapixels}
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close export dialog"
            className="h-8 w-8 rounded-md text-[#9AA2B4] hover:text-white hover:bg-[#232836] flex items-center justify-center transition-colors cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="flex-1 overflow-y-auto studio-scroll p-6 grid grid-cols-1 md:grid-cols-12 gap-6">
          {/* Live Rendered Proof Preview */}
          <div className="md:col-span-5 flex flex-col items-center justify-center bg-[#0E1015] border border-[#222633] rounded-lg p-4 min-h-[260px]">
            {isRenderingPreview ? (
              <div className="flex flex-col items-center gap-2 text-xs text-[#9AA2B4]">
                <Loader2 className="w-5 h-5 animate-spin text-[#3B82F6]" />
                <span>Generating print proof…</span>
              </div>
            ) : previewUrl ? (
              <img
                src={previewUrl}
                alt="Rendered poster print proof"
                className="max-h-[340px] w-auto object-contain rounded shadow-lg ring-1 ring-white/10"
              />
            ) : (
              <div className="text-xs text-[#8E96A8]">Preview ready on export</div>
            )}
          </div>

          {/* Export Controls */}
          <div className="md:col-span-7 space-y-5">
            {/* Format */}
            <div className="space-y-2">
              <span className="block text-xs font-semibold text-[#D6DAE4]">File Format</span>
              <div className="grid grid-cols-4 gap-1.5">
                {(
                  [
                    ['png', 'PNG', 'Lossless'],
                    ['jpeg', 'JPG', 'Print Photo'],
                    ['webp', 'WebP', 'Compact HD'],
                    ['svg', 'SVG', 'Vector'],
                  ] as Array<[ExportFormat, string, string]>
                ).map(([fmt, label, desc]) => (
                  <button
                    key={fmt}
                    type="button"
                    onClick={() => setSettings((s) => ({ ...s, format: fmt }))}
                    className={`p-2.5 rounded-lg border text-left transition-colors cursor-pointer ${
                      settings.format === fmt
                        ? 'bg-[#2563EB]/20 border-[#2563EB] text-white'
                        : 'bg-[#1A1D26] border-[#252833] text-[#A2AAB9] hover:text-white'
                    }`}
                  >
                    <div className="text-xs font-bold">{label}</div>
                    <div className="text-[10px] text-[#8E96A8] mt-0.5">{desc}</div>
                  </button>
                ))}
              </div>
            </div>

            {/* Resolution Multiplier */}
            {settings.format !== 'svg' && (
              <div className="space-y-2">
                <span className="block text-xs font-semibold text-[#D6DAE4]">
                  Output Quality & Resolution
                </span>
                <div className="grid grid-cols-4 gap-1.5">
                  {(
                    [
                      [1, '1×', '72 DPI'],
                      [2, '2× HD', '150 DPI'],
                      [3, '3× Ultra', '240 DPI'],
                      [4, '4× Print', '300 DPI'],
                    ] as Array<[1 | 2 | 3 | 4, string, string]>
                  ).map(([scale, title, dpi]) => (
                    <button
                      key={scale}
                      type="button"
                      onClick={() => setSettings((s) => ({ ...s, scale }))}
                      className={`p-2 rounded-lg border text-left transition-colors cursor-pointer ${
                        settings.scale === scale
                          ? 'bg-[#2563EB]/20 border-[#2563EB] text-white'
                          : 'bg-[#1A1D26] border-[#252833] text-[#A2AAB9] hover:text-white'
                      }`}
                    >
                      <div className="text-xs font-semibold">{title}</div>
                      <div className="text-[10px] font-mono text-[#8E96A8] mt-0.5">{dpi}</div>
                    </button>
                  ))}
                </div>
              </div>
            )}

            {/* Compression Quality for JPG / WebP */}
            {(settings.format === 'jpeg' || settings.format === 'webp') && (
              <label className="block space-y-1.5">
                <div className="flex justify-between text-xs">
                  <span className="text-[#D6DAE4] font-medium">Compression Quality</span>
                  <span className="font-mono tabular-nums text-[#E2E6F0]">
                    {Math.round(settings.quality * 100)}%
                  </span>
                </div>
                <input
                  type="range"
                  min={70}
                  max={100}
                  value={Math.round(settings.quality * 100)}
                  onChange={(e) =>
                    setSettings((s) => ({ ...s, quality: Number(e.target.value) / 100 }))
                  }
                  className="w-full studio-slider"
                />
              </label>
            )}

            {/* Print Prepress Options */}
            {settings.format !== 'svg' && (
              <div className="pt-3 border-t border-[#242834] space-y-3">
                <div className="flex items-center gap-2 text-xs font-semibold text-[#D6DAE4]">
                  <Printer className="w-3.5 h-3.5 text-[#60A5FA]" />
                  <span>Print Prepress Options</span>
                </div>

                <label className="flex items-start gap-2.5 cursor-pointer">
                  <input
                    type="checkbox"
                    checked={settings.includeCropMarks}
                    onChange={(e) =>
                      setSettings((s) => ({ ...s, includeCropMarks: e.target.checked }))
                    }
                    className="mt-0.5 accent-[#2563EB]"
                  />
                  <div>
                    <div className="text-xs font-medium text-[#E6E9F0]">
                      Add Print Bleed & Trim Crop Marks
                    </div>
                    <div className="text-[11px] text-[#8E96A8]">
                      Adds 36 px white trim margin and precision corner registration marks for print shops.
                    </div>
                  </div>
                </label>

                {settings.format === 'png' && (
                  <label className="flex items-start gap-2.5 cursor-pointer">
                    <input
                      type="checkbox"
                      checked={settings.transparentBackground}
                      onChange={(e) =>
                        setSettings((s) => ({ ...s, transparentBackground: e.target.checked }))
                      }
                      className="mt-0.5 accent-[#2563EB]"
                    />
                    <div>
                      <div className="text-xs font-medium text-[#E6E9F0]">
                        Transparent Background
                      </div>
                      <div className="text-[11px] text-[#8E96A8]">
                        Omits base canvas fill so typography and cutouts export with alpha transparency.
                      </div>
                    </div>
                  </label>
                )}
              </div>
            )}

            {errorMsg && (
              <div className="p-3 rounded-lg bg-[#3A1B20] border border-[#7F2D38] text-xs text-[#FCA5A5]">
                {errorMsg}
              </div>
            )}

            {exportedFile && (
              <div className="p-3 rounded-lg bg-[#142D20] border border-[#22543D] text-xs text-[#86EFAC] flex items-center gap-2">
                <Check className="w-4 h-4 shrink-0" />
                <span className="truncate">Downloaded {exportedFile}</span>
              </div>
            )}
          </div>
        </div>

        <div className="px-6 py-4 border-t border-[#242834] bg-[#12141B] flex items-center justify-end gap-3">
          <button
            type="button"
            onClick={onClose}
            className="h-9 px-4 rounded-md text-xs font-medium text-[#C6CBD8] hover:text-white hover:bg-[#1E222D] transition-colors cursor-pointer"
          >
            Cancel
          </button>
          <button
            type="button"
            disabled={isExporting}
            onClick={handleDownload}
            className="h-9 px-5 rounded-md bg-[#2563EB] hover:bg-[#1D4ED8] disabled:opacity-50 text-white text-xs font-semibold inline-flex items-center gap-2 transition-colors cursor-pointer"
          >
            {isExporting ? (
              <>
                <Loader2 className="w-4 h-4 animate-spin" />
                <span>Rendering {settings.scale}× Master…</span>
              </>
            ) : (
              <>
                <Download className="w-4 h-4" />
                <span>
                  Download {settings.format.toUpperCase()} ({meta.pixelWidth} × {meta.pixelHeight})
                </span>
              </>
            )}
          </button>
        </div>
      </div>
    </div>
  );
};
