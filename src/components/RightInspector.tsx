import React from 'react';
import {
  AlignCenter,
  AlignHorizontalJustifyCenter,
  AlignHorizontalJustifyEnd,
  AlignHorizontalJustifyStart,
  AlignLeft,
  AlignRight,
  AlignVerticalJustifyCenter,
  AlignVerticalJustifyEnd,
  AlignVerticalJustifyStart,
  FlipHorizontal2,
  FlipVertical2,
  Italic,
  Maximize2,
  RotateCcw,
} from 'lucide-react';
import type {
  BlendMode,
  ImageLayer,
  PosterDocument,
  PosterLayer,
  ShapeLayer,
  StickerLayer,
  TextLayer,
} from '../types/poster';
import { PHOTO_FILTER_PRESETS, POSTER_FONTS } from '../data/presets';
import type { AlignCommand } from '../utils/posterEngine';
import { DEFAULT_IMAGE_FILTERS } from '../utils/posterEngine';

interface RightInspectorProps {
  variant?: 'sidebar' | 'sheet';
  doc: PosterDocument;
  selectedLayer: PosterLayer | null;
  onCommitLayer: (id: string, patch: Partial<PosterLayer>) => void;
  onAlignLayer: (id: string, cmd: AlignCommand) => void;
  onFitImageToCanvas: (id: string) => void;
  onOpenSizeModal: () => void;
}

const BLEND_MODES: Array<{ value: BlendMode; label: string }> = [
  { value: 'normal', label: 'Normal' },
  { value: 'multiply', label: 'Multiply' },
  { value: 'screen', label: 'Screen' },
  { value: 'overlay', label: 'Overlay' },
  { value: 'soft-light', label: 'Soft Light' },
  { value: 'darken', label: 'Darken' },
  { value: 'lighten', label: 'Lighten' },
  { value: 'difference', label: 'Difference' },
  { value: 'luminosity', label: 'Luminosity' },
];

export const RightInspector: React.FC<RightInspectorProps> = ({
  variant = 'sidebar',
  doc,
  selectedLayer,
  onCommitLayer,
  onAlignLayer,
  onFitImageToCanvas,
  onOpenSizeModal,
}) => {
  const isSheet = variant === 'sheet';

  if (!selectedLayer) {
    return (
      <aside
        aria-label="Poster inspector"
        className={
          isSheet
            ? 'w-full select-none space-y-5'
            : 'w-[276px] lg:w-[292px] shrink-0 bg-[#14161C] border-l border-[#252833] flex flex-col min-h-0 select-none'
        }
      >
        {!isSheet && (
          <div className="h-11 shrink-0 px-4 border-b border-[#222530] flex items-center justify-between">
            <h2 className="text-xs font-semibold tracking-wide text-[#E6E9F0]">Artboard</h2>
            <span className="text-[11px] font-mono tabular-nums text-[#8E96A8]">
              {doc.width} × {doc.height}
            </span>
          </div>
        )}

        <div className={isSheet ? 'space-y-5' : 'flex-1 overflow-y-auto studio-scroll p-4 space-y-5'}>
          <div className="space-y-2.5">
            <h3 className="text-xs font-semibold text-[#D6DAE4]">Canvas Format</h3>
            <div className="p-3 rounded-xl bg-[#1A1D26] border border-[#252833] space-y-2">
              <div className="text-sm font-semibold text-white">{doc.formatLabel}</div>
              <div className="text-xs font-mono tabular-nums text-[#9AA2B4]">
                {doc.width} × {doc.height} px · 4× Export Ready
              </div>
              <button
                type="button"
                onClick={onOpenSizeModal}
                className="w-full mt-1 min-h-[40px] py-2 px-3 rounded-lg bg-[#232734] hover:bg-[#2C3142] text-xs font-medium text-[#E6E9F0] flex items-center justify-center gap-1.5 transition-colors cursor-pointer"
              >
                <Maximize2 className="w-3.5 h-3.5" />
                <span>Resize Artboard</span>
              </button>
            </div>
          </div>

          <div className="pt-3 border-t border-[#222530] space-y-2">
            <h3 className="text-xs font-semibold text-[#D6DAE4]">Studio Tips</h3>
            <ul className="text-xs text-[#9AA2B4] space-y-2 leading-relaxed">
              <li>Tap any headline, photo, or vector mark on the poster to customize it.</li>
              <li>Double-tap text directly on the canvas for quick inline editing.</li>
              <li>Pinch with two fingers on mobile to zoom in and out smoothly.</li>
              <li>Export at 4× Print (300 DPI) for razor-sharp posters and banners.</li>
            </ul>
          </div>
        </div>
      </aside>
    );
  }

  const update = (patch: Partial<PosterLayer>) => onCommitLayer(selectedLayer.id, patch);

  return (
    <aside
      aria-label="Layer properties inspector"
      className={
        isSheet
          ? 'w-full select-none space-y-5'
          : 'w-[276px] lg:w-[292px] shrink-0 bg-[#14161C] border-l border-[#252833] flex flex-col min-h-0 select-none'
      }
    >
      {!isSheet && (
        <div className="h-11 shrink-0 px-4 border-b border-[#222530] flex items-center justify-between gap-2">
          <input
            type="text"
            value={selectedLayer.name}
            aria-label="Layer name"
            onChange={(e) => update({ name: e.target.value })}
            className="bg-transparent text-xs font-semibold text-[#F2F4F8] outline-none border-b border-transparent focus:border-[#2563EB] py-0.5 min-w-0 flex-1 truncate"
          />
          <span className="text-[10px] font-mono uppercase text-[#8E96A8] shrink-0">
            {selectedLayer.type}
          </span>
        </div>
      )}

      <div className={isSheet ? 'space-y-5' : 'flex-1 overflow-y-auto studio-scroll p-4 space-y-5'}>
        {/* ALIGNMENT & POSITION */}
        <section className="space-y-3">
          <div className="flex items-center justify-between">
            <h3 className="text-[11px] font-semibold text-[#A2AAB9]">Align & Transform</h3>
          </div>

          <div className="grid grid-cols-6 gap-1">
            {(
              [
                ['left', AlignHorizontalJustifyStart, 'Align Left'],
                ['center-h', AlignHorizontalJustifyCenter, 'Center Horizontally'],
                ['right', AlignHorizontalJustifyEnd, 'Align Right'],
                ['top', AlignVerticalJustifyStart, 'Align Top'],
                ['center-v', AlignVerticalJustifyCenter, 'Center Vertically'],
                ['bottom', AlignVerticalJustifyEnd, 'Align Bottom'],
              ] as Array<[AlignCommand, React.ComponentType<{ className?: string }>, string]>
            ).map(([cmd, Icon, title]) => (
              <button
                key={cmd}
                type="button"
                onClick={() => onAlignLayer(selectedLayer.id, cmd)}
                aria-label={title}
                title={title}
                className="h-8 rounded bg-[#1A1D26] hover:bg-[#252A38] border border-[#252833] text-[#C6CBD8] hover:text-white flex items-center justify-center transition-colors cursor-pointer"
              >
                <Icon className="w-3.5 h-3.5" />
              </button>
            ))}
          </div>

          <div className="grid grid-cols-2 gap-2">
            {(
              [
                ['X', 'x', selectedLayer.x],
                ['Y', 'y', selectedLayer.y],
                ['W', 'width', selectedLayer.width],
                ['H', 'height', selectedLayer.height],
              ] as Array<[string, 'x' | 'y' | 'width' | 'height', number]>
            ).map(([lbl, key, val]) => (
              <label
                key={key}
                className="flex items-center justify-between gap-2 bg-[#1A1D26] border border-[#252833] focus-within:border-[#2563EB] rounded px-2.5 py-1.5"
              >
                <span className="text-[11px] font-mono text-[#7E8799]">{lbl}</span>
                <input
                  type="number"
                  value={Math.round(val)}
                  onChange={(e) => {
                    const num = Number(e.target.value);
                    if (!Number.isNaN(num)) {
                      update({ [key]: key === 'width' || key === 'height' ? Math.max(12, num) : num });
                    }
                  }}
                  className="w-16 bg-transparent text-right text-xs font-mono tabular-nums text-[#F2F4F8] outline-none"
                />
              </label>
            ))}
          </div>

          <div className="grid grid-cols-2 gap-3">
            <label className="space-y-1">
              <div className="flex justify-between text-[11px]">
                <span className="text-[#9AA2B4]">Rotation</span>
                <span className="font-mono tabular-nums text-[#E2E6F0]">
                  {selectedLayer.rotation}°
                </span>
              </div>
              <input
                type="range"
                min={-180}
                max={180}
                value={selectedLayer.rotation}
                onChange={(e) => update({ rotation: Number(e.target.value) })}
                className="w-full studio-slider"
              />
            </label>

            <label className="space-y-1">
              <div className="flex justify-between text-[11px]">
                <span className="text-[#9AA2B4]">Opacity</span>
                <span className="font-mono tabular-nums text-[#E2E6F0]">
                  {Math.round(selectedLayer.opacity * 100)}%
                </span>
              </div>
              <input
                type="range"
                min={0}
                max={100}
                value={Math.round(selectedLayer.opacity * 100)}
                onChange={(e) => update({ opacity: Number(e.target.value) / 100 })}
                className="w-full studio-slider"
              />
            </label>
          </div>

          <label className="block space-y-1">
            <span className="text-[11px] text-[#9AA2B4]">Blend Mode</span>
            <select
              value={selectedLayer.blendMode}
              onChange={(e) => update({ blendMode: e.target.value as BlendMode })}
              className="w-full bg-[#1A1D26] border border-[#252833] rounded px-2.5 py-1.5 text-xs text-[#E6E9F0] outline-none focus:border-[#2563EB]"
            >
              {BLEND_MODES.map((bm) => (
                <option key={bm.value} value={bm.value}>
                  {bm.label}
                </option>
              ))}
            </select>
          </label>
        </section>

        {/* TEXT PROPERTIES */}
        {selectedLayer.type === 'text' && (
          <TextInspectorSection
            layer={selectedLayer}
            onChange={(patch) => update(patch)}
          />
        )}

        {/* IMAGE PROPERTIES */}
        {selectedLayer.type === 'image' && (
          <ImageInspectorSection
            layer={selectedLayer}
            onChange={(patch) => update(patch)}
            onFitToCanvas={() => onFitImageToCanvas(selectedLayer.id)}
          />
        )}

        {/* SHAPE PROPERTIES */}
        {selectedLayer.type === 'shape' && (
          <ShapeInspectorSection
            layer={selectedLayer}
            onChange={(patch) => update(patch)}
          />
        )}

        {/* STICKER PROPERTIES */}
        {selectedLayer.type === 'sticker' && (
          <StickerInspectorSection
            layer={selectedLayer}
            onChange={(patch) => update(patch)}
          />
        )}

        {/* DROP SHADOW (SHARED ACROSS ALL LAYER TYPES) */}
        <section className="pt-4 border-t border-[#222530] space-y-3">
          <div className="flex items-center justify-between">
            <h3 className="text-[11px] font-semibold text-[#A2AAB9]">Drop Shadow</h3>
            <label className="inline-flex items-center gap-1.5 text-[11px] text-[#C6CBD8] cursor-pointer">
              <input
                type="checkbox"
                checked={selectedLayer.shadow.enabled}
                onChange={(e) =>
                  update({
                    shadow: {
                      ...selectedLayer.shadow,
                      enabled: e.target.checked,
                      blur: selectedLayer.shadow.blur || 20,
                      offsetY: selectedLayer.shadow.offsetY || 8,
                      color: selectedLayer.shadow.color || '#000000',
                    },
                  })
                }
                className="accent-[#2563EB]"
              />
              <span>Enable</span>
            </label>
          </div>

          {selectedLayer.shadow.enabled && (
            <div className="space-y-2.5">
              <div className="flex items-center justify-between gap-2 bg-[#1A1D26] border border-[#252833] rounded px-2.5 py-1.5">
                <span className="text-[11px] text-[#9AA2B4]">Shadow Color</span>
                <input
                  type="color"
                  value={
                    selectedLayer.shadow.color.startsWith('#')
                      ? selectedLayer.shadow.color
                      : '#000000'
                  }
                  onChange={(e) =>
                    update({
                      shadow: { ...selectedLayer.shadow, color: e.target.value },
                    })
                  }
                  className="w-6 h-5 bg-transparent border-0 cursor-pointer"
                />
              </div>

              <label className="block space-y-1">
                <div className="flex justify-between text-[11px]">
                  <span className="text-[#9AA2B4]">Blur Radius</span>
                  <span className="font-mono tabular-nums text-[#E2E6F0]">
                    {selectedLayer.shadow.blur} px
                  </span>
                </div>
                <input
                  type="range"
                  min={0}
                  max={80}
                  value={selectedLayer.shadow.blur}
                  onChange={(e) =>
                    update({
                      shadow: { ...selectedLayer.shadow, blur: Number(e.target.value) },
                    })
                  }
                  className="w-full studio-slider"
                />
              </label>

              <div className="grid grid-cols-2 gap-2">
                <label className="space-y-1">
                  <div className="flex justify-between text-[11px]">
                    <span className="text-[#9AA2B4]">Offset X</span>
                    <span className="font-mono tabular-nums text-[#E2E6F0]">
                      {selectedLayer.shadow.offsetX}
                    </span>
                  </div>
                  <input
                    type="range"
                    min={-40}
                    max={40}
                    value={selectedLayer.shadow.offsetX}
                    onChange={(e) =>
                      update({
                        shadow: { ...selectedLayer.shadow, offsetX: Number(e.target.value) },
                      })
                    }
                    className="w-full studio-slider"
                  />
                </label>

                <label className="space-y-1">
                  <div className="flex justify-between text-[11px]">
                    <span className="text-[#9AA2B4]">Offset Y</span>
                    <span className="font-mono tabular-nums text-[#E2E6F0]">
                      {selectedLayer.shadow.offsetY}
                    </span>
                  </div>
                  <input
                    type="range"
                    min={-40}
                    max={40}
                    value={selectedLayer.shadow.offsetY}
                    onChange={(e) =>
                      update({
                        shadow: { ...selectedLayer.shadow, offsetY: Number(e.target.value) },
                      })
                    }
                    className="w-full studio-slider"
                  />
                </label>
              </div>
            </div>
          )}
        </section>
      </div>
    </aside>
  );
};

/* --- Sub-Inspectors --- */

const TextInspectorSection: React.FC<{
  layer: TextLayer;
  onChange: (patch: Partial<TextLayer>) => void;
}> = ({ layer, onChange }) => {
  return (
    <section className="pt-4 border-t border-[#222530] space-y-3.5">
      <h3 className="text-[11px] font-semibold text-[#A2AAB9]">Typography</h3>

      <label className="block space-y-1">
        <span className="text-[11px] text-[#9AA2B4]">Text Content</span>
        <textarea
          rows={3}
          value={layer.text}
          onChange={(e) => onChange({ text: e.target.value })}
          className="w-full bg-[#1A1D26] border border-[#252833] focus:border-[#2563EB] rounded-md px-2.5 py-2 text-xs text-[#F2F4F8] outline-none resize-y"
        />
      </label>

      <label className="block space-y-1">
        <span className="text-[11px] text-[#9AA2B4]">Typeface</span>
        <select
          value={layer.fontFamily}
          onChange={(e) => onChange({ fontFamily: e.target.value })}
          className="w-full bg-[#1A1D26] border border-[#252833] focus:border-[#2563EB] rounded px-2.5 py-1.5 text-xs text-[#F2F4F8] outline-none"
        >
          {POSTER_FONTS.map((font) => (
            <option key={font.name} value={font.name}>
              {font.name} ({font.category})
            </option>
          ))}
        </select>
      </label>

      <div className="grid grid-cols-2 gap-2">
        <label className="space-y-1">
          <span className="text-[11px] text-[#9AA2B4]">Size (px)</span>
          <input
            type="number"
            min={10}
            max={400}
            value={layer.fontSize}
            onChange={(e) => onChange({ fontSize: Math.max(10, Number(e.target.value) || 12) })}
            className="w-full bg-[#1A1D26] border border-[#252833] focus:border-[#2563EB] rounded px-2.5 py-1.5 text-xs font-mono tabular-nums text-[#F2F4F8] outline-none"
          />
        </label>

        <label className="space-y-1">
          <span className="text-[11px] text-[#9AA2B4]">Weight</span>
          <select
            value={layer.fontWeight}
            onChange={(e) => onChange({ fontWeight: Number(e.target.value) })}
            className="w-full bg-[#1A1D26] border border-[#252833] focus:border-[#2563EB] rounded px-2 py-1.5 text-xs text-[#F2F4F8] outline-none"
          >
            <option value={400}>Regular (400)</option>
            <option value={500}>Medium (500)</option>
            <option value={600}>SemiBold (600)</option>
            <option value={700}>Bold (700)</option>
            <option value={800}>ExtraBold (800)</option>
            <option value={900}>Black (900)</option>
          </select>
        </label>
      </div>

      <div className="flex items-center gap-1">
        {(
          [
            ['left', AlignLeft, 'Align text left'],
            ['center', AlignCenter, 'Align text center'],
            ['right', AlignRight, 'Align text right'],
          ] as Array<['left' | 'center' | 'right', React.ComponentType<{ className?: string }>, string]>
        ).map(([align, Icon, label]) => (
          <button
            key={align}
            type="button"
            aria-label={label}
            onClick={() => onChange({ textAlign: align })}
            className={`flex-1 h-8 rounded border flex items-center justify-center transition-colors cursor-pointer ${
              layer.textAlign === align
                ? 'bg-[#2563EB] border-[#2563EB] text-white'
                : 'bg-[#1A1D26] border-[#252833] text-[#C6CBD8] hover:text-white'
            }`}
          >
            <Icon className="w-3.5 h-3.5" />
          </button>
        ))}

        <button
          type="button"
          aria-label="Toggle italic"
          onClick={() =>
            onChange({ fontStyle: layer.fontStyle === 'italic' ? 'normal' : 'italic' })
          }
          className={`h-8 w-9 rounded border flex items-center justify-center transition-colors cursor-pointer ${
            layer.fontStyle === 'italic'
              ? 'bg-[#2563EB] border-[#2563EB] text-white'
              : 'bg-[#1A1D26] border-[#252833] text-[#C6CBD8] hover:text-white'
          }`}
        >
          <Italic className="w-3.5 h-3.5" />
        </button>

        <button
          type="button"
          aria-label="Toggle uppercase"
          onClick={() =>
            onChange({
              textTransform: layer.textTransform === 'uppercase' ? 'none' : 'uppercase',
            })
          }
          className={`h-8 px-2.5 rounded border text-[11px] font-semibold transition-colors cursor-pointer ${
            layer.textTransform === 'uppercase'
              ? 'bg-[#2563EB] border-[#2563EB] text-white'
              : 'bg-[#1A1D26] border-[#252833] text-[#C6CBD8] hover:text-white'
          }`}
        >
          AA
        </button>
      </div>

      <div className="grid grid-cols-2 gap-3">
        <label className="space-y-1">
          <div className="flex justify-between text-[11px]">
            <span className="text-[#9AA2B4]">Line Height</span>
            <span className="font-mono tabular-nums text-[#E2E6F0]">
              {layer.lineHeight.toFixed(2)}
            </span>
          </div>
          <input
            type="range"
            min={0.75}
            max={2.2}
            step={0.02}
            value={layer.lineHeight}
            onChange={(e) => onChange({ lineHeight: Number(e.target.value) })}
            className="w-full studio-slider"
          />
        </label>

        <label className="space-y-1">
          <div className="flex justify-between text-[11px]">
            <span className="text-[#9AA2B4]">Tracking</span>
            <span className="font-mono tabular-nums text-[#E2E6F0]">
              {layer.letterSpacing.toFixed(2)}em
            </span>
          </div>
          <input
            type="range"
            min={-0.08}
            max={0.5}
            step={0.01}
            value={layer.letterSpacing}
            onChange={(e) => onChange({ letterSpacing: Number(e.target.value) })}
            className="w-full studio-slider"
          />
        </label>
      </div>

      {/* Text Fill & Gradient */}
      <div className="space-y-2.5 pt-2 border-t border-[#222530]">
        <div className="flex items-center justify-between">
          <span className="text-[11px] text-[#9AA2B4]">Text Color</span>
          <label className="inline-flex items-center gap-1.5 text-[11px] text-[#C6CBD8] cursor-pointer">
            <input
              type="checkbox"
              checked={layer.useGradient}
              onChange={(e) => onChange({ useGradient: e.target.checked })}
              className="accent-[#2563EB]"
            />
            <span>Gradient Fill</span>
          </label>
        </div>

        <div className="grid grid-cols-2 gap-2">
          <label className="flex items-center gap-2 bg-[#1A1D26] border border-[#252833] rounded px-2 py-1.5">
            <input
              type="color"
              value={layer.color}
              onChange={(e) => onChange({ color: e.target.value })}
              className="w-5 h-5 bg-transparent border-0 cursor-pointer"
            />
            <span className="text-[11px] font-mono uppercase text-[#D6DAE4]">{layer.color}</span>
          </label>

          {layer.useGradient && (
            <label className="flex items-center gap-2 bg-[#1A1D26] border border-[#252833] rounded px-2 py-1.5">
              <input
                type="color"
                value={layer.gradientColor2}
                onChange={(e) => onChange({ gradientColor2: e.target.value })}
                className="w-5 h-5 bg-transparent border-0 cursor-pointer"
              />
              <span className="text-[11px] font-mono uppercase text-[#D6DAE4]">
                {layer.gradientColor2}
              </span>
            </label>
          )}
        </div>

        {/* Text Stroke */}
        <div className="grid grid-cols-2 gap-2 items-center">
          <label className="space-y-1">
            <div className="flex justify-between text-[11px]">
              <span className="text-[#9AA2B4]">Outline</span>
              <span className="font-mono tabular-nums text-[#E2E6F0]">{layer.strokeWidth} px</span>
            </div>
            <input
              type="range"
              min={0}
              max={12}
              step={0.5}
              value={layer.strokeWidth}
              onChange={(e) => onChange({ strokeWidth: Number(e.target.value) })}
              className="w-full studio-slider"
            />
          </label>

          <label className="flex items-center gap-2 bg-[#1A1D26] border border-[#252833] rounded px-2 py-1.5 mt-3">
            <input
              type="color"
              value={layer.strokeColor}
              onChange={(e) => onChange({ strokeColor: e.target.value })}
              className="w-5 h-5 bg-transparent border-0 cursor-pointer"
            />
            <span className="text-[11px] font-mono uppercase text-[#D6DAE4]">
              {layer.strokeColor}
            </span>
          </label>
        </div>

        {/* Text Highlight Box */}
        <div className="space-y-2 pt-1">
          <div className="flex items-center justify-between">
            <span className="text-[11px] text-[#9AA2B4]">Highlight Box</span>
            <label className="inline-flex items-center gap-1.5 text-[11px] text-[#C6CBD8] cursor-pointer">
              <input
                type="checkbox"
                checked={layer.backgroundColor !== 'transparent'}
                onChange={(e) =>
                  onChange({
                    backgroundColor: e.target.checked ? '#F05A28' : 'transparent',
                    backgroundPadding: e.target.checked ? layer.backgroundPadding || 14 : 0,
                  })
                }
                className="accent-[#2563EB]"
              />
              <span>Fill Box</span>
            </label>
          </div>
          {layer.backgroundColor !== 'transparent' && (
            <div className="grid grid-cols-2 gap-2">
              <label className="flex items-center gap-2 bg-[#1A1D26] border border-[#252833] rounded px-2 py-1.5">
                <input
                  type="color"
                  value={layer.backgroundColor}
                  onChange={(e) => onChange({ backgroundColor: e.target.value })}
                  className="w-5 h-5 bg-transparent border-0 cursor-pointer"
                />
                <span className="text-[11px] font-mono uppercase text-[#D6DAE4]">
                  {layer.backgroundColor}
                </span>
              </label>
              <label className="flex items-center justify-between gap-2 bg-[#1A1D26] border border-[#252833] rounded px-2 py-1.5">
                <span className="text-[10px] text-[#8E96A8]">Pad</span>
                <input
                  type="number"
                  min={0}
                  max={60}
                  value={layer.backgroundPadding}
                  onChange={(e) => onChange({ backgroundPadding: Number(e.target.value) || 0 })}
                  className="w-12 bg-transparent text-right text-xs font-mono tabular-nums text-white outline-none"
                />
              </label>
            </div>
          )}
        </div>
      </div>
    </section>
  );
};

const ImageInspectorSection: React.FC<{
  layer: ImageLayer;
  onChange: (patch: Partial<ImageLayer>) => void;
  onFitToCanvas: () => void;
}> = ({ layer, onChange, onFitToCanvas }) => {
  return (
    <section className="pt-4 border-t border-[#222530] space-y-3.5">
      <div className="flex items-center justify-between">
        <h3 className="text-[11px] font-semibold text-[#A2AAB9]">Photo & Color Grade</h3>
        <button
          type="button"
          onClick={onFitToCanvas}
          className="text-[11px] text-[#60A5FA] hover:text-[#93C5FD] font-medium cursor-pointer"
        >
          Fill Artboard
        </button>
      </div>

      <div className="grid grid-cols-2 gap-1.5">
        <button
          type="button"
          onClick={() => onChange({ flipX: !layer.flipX })}
          className={`py-1.5 px-2.5 rounded border text-[11px] font-medium flex items-center justify-center gap-1.5 cursor-pointer ${
            layer.flipX
              ? 'bg-[#2563EB]/20 border-[#2563EB] text-white'
              : 'bg-[#1A1D26] border-[#252833] text-[#C6CBD8]'
          }`}
        >
          <FlipHorizontal2 className="w-3.5 h-3.5" />
          <span>Flip H</span>
        </button>
        <button
          type="button"
          onClick={() => onChange({ flipY: !layer.flipY })}
          className={`py-1.5 px-2.5 rounded border text-[11px] font-medium flex items-center justify-center gap-1.5 cursor-pointer ${
            layer.flipY
              ? 'bg-[#2563EB]/20 border-[#2563EB] text-white'
              : 'bg-[#1A1D26] border-[#252833] text-[#C6CBD8]'
          }`}
        >
          <FlipVertical2 className="w-3.5 h-3.5" />
          <span>Flip V</span>
        </button>
      </div>

      <div className="grid grid-cols-2 gap-2">
        <label className="space-y-1">
          <div className="flex justify-between text-[11px]">
            <span className="text-[#9AA2B4]">Radius</span>
            <span className="font-mono tabular-nums text-[#E2E6F0]">{layer.borderRadius}px</span>
          </div>
          <input
            type="range"
            min={0}
            max={240}
            value={layer.borderRadius}
            onChange={(e) => onChange({ borderRadius: Number(e.target.value) })}
            className="w-full studio-slider"
          />
        </label>

        <label className="space-y-1">
          <div className="flex justify-between text-[11px]">
            <span className="text-[#9AA2B4]">Scrim Tint</span>
            <span className="font-mono tabular-nums text-[#E2E6F0]">
              {Math.round(layer.overlayOpacity * 100)}%
            </span>
          </div>
          <input
            type="range"
            min={0}
            max={85}
            value={Math.round(layer.overlayOpacity * 100)}
            onChange={(e) => onChange({ overlayOpacity: Number(e.target.value) / 100 })}
            className="w-full studio-slider"
          />
        </label>
      </div>

      {/* Filter Presets */}
      <div className="space-y-2">
        <div className="flex items-center justify-between">
          <span className="text-[11px] text-[#9AA2B4]">Cinematic Grade Presets</span>
          <button
            type="button"
            onClick={() =>
              onChange({ filters: { ...DEFAULT_IMAGE_FILTERS }, filterPreset: 'original' })
            }
            className="text-[10px] text-[#8E96A8] hover:text-white inline-flex items-center gap-1 cursor-pointer"
          >
            <RotateCcw className="w-3 h-3" />
            <span>Reset</span>
          </button>
        </div>

        <div className="grid grid-cols-2 gap-1.5">
          {PHOTO_FILTER_PRESETS.map((preset) => (
            <button
              key={preset.id}
              type="button"
              onClick={() =>
                onChange({ filters: { ...preset.filters }, filterPreset: preset.id })
              }
              className={`py-1.5 px-2 rounded text-[11px] font-medium border text-left transition-colors cursor-pointer ${
                layer.filterPreset === preset.id
                  ? 'bg-[#2563EB]/20 border-[#2563EB] text-white'
                  : 'bg-[#1A1D26] border-[#252833] text-[#A2AAB9] hover:text-white'
              }`}
            >
              {preset.name}
            </button>
          ))}
        </div>
      </div>

      {/* Fine Filter Sliders */}
      <div className="space-y-2.5 pt-1">
        {(
          [
            ['Brightness', 'brightness', 40, 180, '%'],
            ['Contrast', 'contrast', 40, 180, '%'],
            ['Saturation', 'saturate', 0, 200, '%'],
            ['Grayscale', 'grayscale', 0, 100, '%'],
            ['Warm Sepia', 'sepia', 0, 100, '%'],
            ['Blur', 'blur', 0, 16, 'px'],
          ] as Array<[string, keyof ImageLayer['filters'], number, number, string]>
        ).map(([lbl, key, min, max, unit]) => (
          <label key={key} className="block space-y-1">
            <div className="flex justify-between text-[11px]">
              <span className="text-[#9AA2B4]">{lbl}</span>
              <span className="font-mono tabular-nums text-[#E2E6F0]">
                {layer.filters[key]}
                {unit}
              </span>
            </div>
            <input
              type="range"
              min={min}
              max={max}
              value={layer.filters[key]}
              onChange={(e) =>
                onChange({
                  filterPreset: 'custom',
                  filters: { ...layer.filters, [key]: Number(e.target.value) },
                })
              }
              className="w-full studio-slider"
            />
          </label>
        ))}
      </div>
    </section>
  );
};

const ShapeInspectorSection: React.FC<{
  layer: ShapeLayer;
  onChange: (patch: Partial<ShapeLayer>) => void;
}> = ({ layer, onChange }) => {
  return (
    <section className="pt-4 border-t border-[#222530] space-y-3.5">
      <h3 className="text-[11px] font-semibold text-[#A2AAB9]">Shape Style</h3>

      <div className="flex items-center justify-between">
        <span className="text-[11px] text-[#9AA2B4]">Fill</span>
        <div className="flex items-center gap-3">
          <label className="inline-flex items-center gap-1 text-[11px] text-[#C6CBD8] cursor-pointer">
            <input
              type="checkbox"
              checked={layer.fill === 'transparent'}
              onChange={(e) =>
                onChange({ fill: e.target.checked ? 'transparent' : '#2563EB' })
              }
              className="accent-[#2563EB]"
            />
            <span>None</span>
          </label>
          {layer.fill !== 'transparent' && (
            <label className="inline-flex items-center gap-1 text-[11px] text-[#C6CBD8] cursor-pointer">
              <input
                type="checkbox"
                checked={layer.useGradient}
                onChange={(e) => onChange({ useGradient: e.target.checked })}
                className="accent-[#2563EB]"
              />
              <span>Gradient</span>
            </label>
          )}
        </div>
      </div>

      {layer.fill !== 'transparent' && (
        <div className="grid grid-cols-2 gap-2">
          <label className="flex items-center gap-2 bg-[#1A1D26] border border-[#252833] rounded px-2 py-1.5">
            <input
              type="color"
              value={layer.fill}
              onChange={(e) => onChange({ fill: e.target.value })}
              className="w-5 h-5 bg-transparent border-0 cursor-pointer"
            />
            <span className="text-[11px] font-mono uppercase text-[#D6DAE4]">{layer.fill}</span>
          </label>
          {layer.useGradient && (
            <label className="flex items-center gap-2 bg-[#1A1D26] border border-[#252833] rounded px-2 py-1.5">
              <input
                type="color"
                value={layer.gradientColor2}
                onChange={(e) => onChange({ gradientColor2: e.target.value })}
                className="w-5 h-5 bg-transparent border-0 cursor-pointer"
              />
              <span className="text-[11px] font-mono uppercase text-[#D6DAE4]">
                {layer.gradientColor2}
              </span>
            </label>
          )}
        </div>
      )}

      <div className="grid grid-cols-2 gap-2 items-center">
        <label className="space-y-1">
          <div className="flex justify-between text-[11px]">
            <span className="text-[#9AA2B4]">Stroke</span>
            <span className="font-mono tabular-nums text-[#E2E6F0]">{layer.strokeWidth}px</span>
          </div>
          <input
            type="range"
            min={0}
            max={24}
            value={layer.strokeWidth}
            onChange={(e) => onChange({ strokeWidth: Number(e.target.value) })}
            className="w-full studio-slider"
          />
        </label>
        <label className="flex items-center gap-2 bg-[#1A1D26] border border-[#252833] rounded px-2 py-1.5 mt-3">
          <input
            type="color"
            value={layer.strokeColor}
            onChange={(e) => onChange({ strokeColor: e.target.value })}
            className="w-5 h-5 bg-transparent border-0 cursor-pointer"
          />
          <span className="text-[11px] font-mono uppercase text-[#D6DAE4]">
            {layer.strokeColor}
          </span>
        </label>
      </div>

      <div className="flex items-center justify-between">
        <label className="inline-flex items-center gap-1.5 text-[11px] text-[#C6CBD8] cursor-pointer">
          <input
            type="checkbox"
            checked={layer.strokeDashed}
            onChange={(e) => onChange({ strokeDashed: e.target.checked })}
            className="accent-[#2563EB]"
          />
          <span>Dashed Stroke</span>
        </label>
      </div>

      {(layer.shapeKind === 'rectangle' || layer.shapeKind === 'frame') && (
        <label className="block space-y-1">
          <div className="flex justify-between text-[11px]">
            <span className="text-[#9AA2B4]">Corner Radius</span>
            <span className="font-mono tabular-nums text-[#E2E6F0]">{layer.borderRadius}px</span>
          </div>
          <input
            type="range"
            min={0}
            max={160}
            value={layer.borderRadius}
            onChange={(e) => onChange({ borderRadius: Number(e.target.value) })}
            className="w-full studio-slider"
          />
        </label>
      )}
    </section>
  );
};

const StickerInspectorSection: React.FC<{
  layer: StickerLayer;
  onChange: (patch: Partial<StickerLayer>) => void;
}> = ({ layer, onChange }) => {
  return (
    <section className="pt-4 border-t border-[#222530] space-y-3.5">
      <h3 className="text-[11px] font-semibold text-[#A2AAB9]">Vector Mark Colors</h3>
      <div className="grid grid-cols-2 gap-2">
        <label className="space-y-1">
          <span className="text-[11px] text-[#9AA2B4]">Primary</span>
          <div className="flex items-center gap-2 bg-[#1A1D26] border border-[#252833] rounded px-2 py-1.5">
            <input
              type="color"
              value={layer.color}
              onChange={(e) => onChange({ color: e.target.value })}
              className="w-5 h-5 bg-transparent border-0 cursor-pointer"
            />
            <span className="text-[11px] font-mono uppercase text-[#D6DAE4]">{layer.color}</span>
          </div>
        </label>

        <label className="space-y-1">
          <span className="text-[11px] text-[#9AA2B4]">Accent</span>
          <div className="flex items-center gap-2 bg-[#1A1D26] border border-[#252833] rounded px-2 py-1.5">
            <input
              type="color"
              value={layer.secondaryColor}
              onChange={(e) => onChange({ secondaryColor: e.target.value })}
              className="w-5 h-5 bg-transparent border-0 cursor-pointer"
            />
            <span className="text-[11px] font-mono uppercase text-[#D6DAE4]">
              {layer.secondaryColor}
            </span>
          </div>
        </label>
      </div>
    </section>
  );
};
