import React, { useMemo, useRef, useState } from 'react';
import {
  ArrowDown,
  ArrowUp,
  Copy,
  Eye,
  EyeOff,
  Image as ImageIcon,
  Layers,
  LayoutTemplate,
  Lock,
  Palette,
  Shapes,
  Trash2,
  Type,
  Unlock,
  Upload,
} from 'lucide-react';
import type {
  BackgroundType,
  PosterBackground,
  PosterLayer,
  PosterTemplate,
  ShapeKind,
  StickerKind,
  TextureOverlayKind,
} from '../types/poster';
import {
  COLOR_PALETTES,
  GRADIENT_PRESETS,
  SHAPE_LIBRARY,
  STICKER_LIBRARY,
  STUDIO_PHOTOS,
} from '../data/presets';
import { POSTER_TEMPLATES } from '../data/templates';
import { buildShapeSvgMarkup, buildStickerSvgMarkup } from '../utils/vectorShapes';

export type StudioTab = 'templates' | 'text' | 'elements' | 'photos' | 'background' | 'layers';

interface LeftStudioPanelProps {
  variant?: 'sidebar' | 'sheet';
  activeTab: StudioTab;
  onTabChange: (tab: StudioTab) => void;
  layers: PosterLayer[];
  selectedLayerId: string | null;
  background: PosterBackground;
  onApplyTemplate: (template: PosterTemplate) => void;
  onAddTextPreset: (preset: 'headline' | 'subhead' | 'editorial' | 'kicker' | 'badge') => void;
  onAddShape: (kind: ShapeKind) => void;
  onAddSticker: (kind: StickerKind) => void;
  onAddPhoto: (src: string, name: string, asFullBackground?: boolean) => void;
  onUpdateBackground: (patch: Partial<PosterBackground>) => void;
  onSelectLayer: (id: string) => void;
  onToggleVisibility: (id: string) => void;
  onToggleLock: (id: string) => void;
  onReorderLayer: (id: string, dir: 'up' | 'down') => void;
  onDuplicateLayer: (id: string) => void;
  onDeleteLayer: (id: string) => void;
  onApplyPaletteToPoster: (colors: [string, string, string, string, string]) => void;
}

const RAIL_TABS: Array<{ id: StudioTab; label: string; icon: React.ComponentType<{ className?: string }> }> = [
  { id: 'templates', label: 'Templates', icon: LayoutTemplate },
  { id: 'text', label: 'Text', icon: Type },
  { id: 'elements', label: 'Elements', icon: Shapes },
  { id: 'photos', label: 'Photos', icon: ImageIcon },
  { id: 'background', label: 'Backdrop', icon: Palette },
  { id: 'layers', label: 'Layers', icon: Layers },
];

export const LeftStudioPanel: React.FC<LeftStudioPanelProps> = ({
  variant = 'sidebar',
  activeTab,
  onTabChange,
  layers,
  selectedLayerId,
  background,
  onApplyTemplate,
  onAddTextPreset,
  onAddShape,
  onAddSticker,
  onAddPhoto,
  onUpdateBackground,
  onSelectLayer,
  onToggleVisibility,
  onToggleLock,
  onReorderLayer,
  onDuplicateLayer,
  onDeleteLayer,
  onApplyPaletteToPoster,
}) => {
  const [templateFilter, setTemplateFilter] = useState<string>('All');
  const fileInputRef = useRef<HTMLInputElement>(null);

  const categories = ['All', 'Concert', 'Luxury', 'Exhibition', 'Commercial', 'Editorial', 'Promo'];

  const filteredTemplates = useMemo(() => {
    if (templateFilter === 'All') return POSTER_TEMPLATES;
    return POSTER_TEMPLATES.filter((t) => t.category === templateFilter);
  }, [templateFilter]);

  const handleUploadFile = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      if (typeof reader.result === 'string') {
        onAddPhoto(reader.result, file.name.replace(/\.[^.]+$/, ''), false);
      }
    };
    reader.readAsDataURL(file);
    e.target.value = '';
  };

  // Display layers top-most first (reverse of canvas draw order)
  const reversedLayers = useMemo(() => [...layers].reverse(), [layers]);

  const isSheet = variant === 'sheet';

  return (
    <aside
      aria-label="Design tools"
      className={
        isSheet
          ? 'w-full select-none'
          : 'flex h-full shrink-0 bg-[#14161C] border-r border-[#252833] select-none'
      }
    >
      {/* Left Icon Rail (Desktop Sidebar Only) */}
      {!isSheet && (
        <nav
          aria-label="Tool categories"
          className="w-[68px] shrink-0 bg-[#111318] border-r border-[#222530] py-2.5 flex flex-col items-center gap-1"
        >
          {RAIL_TABS.map(({ id, label, icon: Icon }) => {
            const isActive = activeTab === id;
            return (
              <button
                key={id}
                type="button"
                onClick={() => onTabChange(id)}
                aria-current={isActive ? 'page' : undefined}
                className={`w-14 py-2 rounded-md flex flex-col items-center justify-center gap-1 transition-colors cursor-pointer focus-visible:outline-2 focus-visible:outline-[#2563EB] ${
                  isActive
                    ? 'bg-[#1E2330] text-white'
                    : 'text-[#8E96A8] hover:text-[#E2E6F0] hover:bg-[#181B24]'
                }`}
              >
                <Icon className={`w-[18px] h-[18px] ${isActive ? 'text-[#60A5FA]' : ''}`} />
                <span className="text-[10px] font-medium leading-none whitespace-nowrap">
                  {label}
                </span>
              </button>
            );
          })}
        </nav>
      )}

      {/* Expandable Tool Drawer / Sheet Body */}
      <div
        className={
          isSheet
            ? 'w-full flex flex-col'
            : 'w-[268px] lg:w-[284px] flex flex-col min-h-0 bg-[#14161C]'
        }
      >
        {!isSheet && (
          <div className="h-11 shrink-0 px-4 border-b border-[#222530] flex items-center justify-between">
            <h2 className="text-xs font-semibold tracking-wide text-[#E6E9F0]">
              {RAIL_TABS.find((t) => t.id === activeTab)?.label}
            </h2>
            {activeTab === 'layers' && (
              <span className="text-[11px] font-mono tabular-nums text-[#8E96A8]">
                {layers.length} total
              </span>
            )}
          </div>
        )}

        <div className={isSheet ? 'space-y-4' : 'flex-1 overflow-y-auto studio-scroll p-4 space-y-5'}>
          {/* TEMPLATES TAB */}
          {activeTab === 'templates' && (
            <>
              <div className="flex flex-wrap gap-1">
                {categories.map((cat) => (
                  <button
                    key={cat}
                    type="button"
                    onClick={() => setTemplateFilter(cat)}
                    className={`px-2.5 py-1 rounded text-[11px] font-medium transition-colors whitespace-nowrap cursor-pointer ${
                      templateFilter === cat
                        ? 'bg-[#2563EB] text-white'
                        : 'bg-[#1B1E27] text-[#A2AAB9] hover:text-white hover:bg-[#232734]'
                    }`}
                  >
                    {cat}
                  </button>
                ))}
              </div>

              <div className="grid grid-cols-2 gap-3">
                {filteredTemplates.map((tpl) => (
                  <button
                    key={tpl.id}
                    type="button"
                    onClick={() => onApplyTemplate(tpl)}
                    className="group text-left rounded-lg overflow-hidden border border-[#252833] hover:border-[#3B82F6] bg-[#191C24] transition-all cursor-pointer focus-visible:outline-2 focus-visible:outline-[#2563EB]"
                  >
                    <div
                      className="aspect-[3/4] w-full relative overflow-hidden"
                      style={{
                        background:
                          tpl.document.background.type === 'solid'
                            ? tpl.document.background.color1
                            : `linear-gradient(${tpl.document.background.gradientAngle}deg, ${tpl.document.background.color1}, ${tpl.document.background.color2})`,
                      }}
                    >
                      {tpl.previewImage ? (
                        <img
                          src={tpl.previewImage}
                          alt={tpl.name}
                          referrerPolicy="no-referrer"
                          className="w-full h-full object-cover group-hover:scale-105 transition-transform duration-300"
                        />
                      ) : (
                        <div className="w-full h-full p-3 relative overflow-hidden">
                          <div
                            className="w-16 h-16 rounded-full absolute -right-3 top-4 opacity-90"
                            style={{ backgroundColor: tpl.accentColor }}
                          />
                          <div
                            className="w-10 h-14 rounded-t-full absolute left-3 top-10 opacity-85"
                            style={{
                              backgroundColor:
                                tpl.document.background.color1 === '#F5EFE4'
                                  ? '#1D4ED8'
                                  : '#F59E0B',
                            }}
                          />
                          <div
                            className="relative z-10 text-[10px] font-mono tracking-widest font-bold"
                            style={{
                              color:
                                tpl.document.background.color1 === '#F5EFE4'
                                  ? '#141414'
                                  : '#E0ECFF',
                            }}
                          >
                            {tpl.category.toUpperCase()}
                          </div>
                        </div>
                      )}
                      <div className="absolute inset-0 bg-gradient-to-t from-black/80 via-black/15 to-transparent opacity-85 group-hover:opacity-95 transition-opacity" />
                      <div className="absolute bottom-2 left-2 right-2">
                        <div className="text-[11px] font-semibold text-white leading-tight truncate">
                          {tpl.name}
                        </div>
                        <div className="text-[10px] text-[#C8CFD9] mt-0.5">{tpl.category}</div>
                      </div>
                    </div>
                  </button>
                ))}
              </div>
            </>
          )}

          {/* TEXT TAB */}
          {activeTab === 'text' && (
            <div className="space-y-3">
              <p className="text-xs text-[#9AA2B4] leading-relaxed">
                Click any typographic lockup to insert onto your poster. Double-click text on the
                canvas to edit directly.
              </p>

              <button
                type="button"
                onClick={() => onAddTextPreset('headline')}
                className="w-full p-3.5 rounded-lg bg-[#1A1D26] hover:bg-[#222633] border border-[#272B38] text-left transition-colors cursor-pointer"
              >
                <div
                  className="text-2xl font-extrabold text-white tracking-tight leading-none"
                  style={{ fontFamily: '"Syne", sans-serif' }}
                >
                  DISPLAY HEADLINE
                </div>
                <div className="text-[11px] text-[#8E96A8] mt-1.5">Syne · 116 px · Bold</div>
              </button>

              <button
                type="button"
                onClick={() => onAddTextPreset('editorial')}
                className="w-full p-3.5 rounded-lg bg-[#1A1D26] hover:bg-[#222633] border border-[#272B38] text-left transition-colors cursor-pointer"
              >
                <div
                  className="text-2xl font-bold italic text-[#F5EFE6] leading-tight"
                  style={{ fontFamily: '"Playfair Display", serif' }}
                >
                  Editorial Serif
                </div>
                <div className="text-[11px] text-[#8E96A8] mt-1">
                  Playfair Display · 96 px · Italic
                </div>
              </button>

              <button
                type="button"
                onClick={() => onAddTextPreset('subhead')}
                className="w-full p-3.5 rounded-lg bg-[#1A1D26] hover:bg-[#222633] border border-[#272B38] text-left transition-colors cursor-pointer"
              >
                <div
                  className="text-lg font-semibold text-[#E6E9F0] tracking-wider uppercase"
                  style={{ fontFamily: '"Oswald", sans-serif' }}
                >
                  EVENT DATE · VENUE INFO
                </div>
                <div className="text-[11px] text-[#8E96A8] mt-1">Oswald · 44 px · Condensed</div>
              </button>

              <button
                type="button"
                onClick={() => onAddTextPreset('kicker')}
                className="w-full p-3.5 rounded-lg bg-[#1A1D26] hover:bg-[#222633] border border-[#272B38] text-left transition-colors cursor-pointer"
              >
                <div
                  className="text-xs font-mono tracking-[0.22em] text-[#93C5FD] uppercase"
                  style={{ fontFamily: '"Space Mono", monospace' }}
                >
                  EDITION 01 · ARCHIVE SERIES
                </div>
                <div className="text-[11px] text-[#8E96A8] mt-1.5">Space Mono · 24 px · Wide</div>
              </button>

              <button
                type="button"
                onClick={() => onAddTextPreset('badge')}
                className="w-full p-3.5 rounded-lg bg-[#1A1D26] hover:bg-[#222633] border border-[#272B38] text-left transition-colors cursor-pointer"
              >
                <span className="inline-block px-2.5 py-1 rounded bg-[#F05A28] text-[#0D0E12] text-xs font-bold tracking-wider uppercase">
                  LIMITED EDITION
                </span>
                <div className="text-[11px] text-[#8E96A8] mt-2">Highlight Tag · Solid Fill</div>
              </button>
            </div>
          )}

          {/* ELEMENTS TAB */}
          {activeTab === 'elements' && (
            <div className="space-y-6">
              <div>
                <h3 className="text-xs font-semibold text-[#D6DAE4] mb-2.5">Geometric Shapes</h3>
                <div className="grid grid-cols-3 gap-2">
                  {SHAPE_LIBRARY.map((sh) => {
                    const previewSvg = buildShapeSvgMarkup({
                      kind: sh.kind,
                      width: 36,
                      height: 36,
                      fill: sh.kind === 'frame' || sh.kind === 'line' ? 'transparent' : '#D6DAE4',
                      useGradient: false,
                      gradientColor2: '#2563EB',
                      gradientAngle: 135,
                      strokeColor: '#D6DAE4',
                      strokeWidth: sh.kind === 'frame' || sh.kind === 'line' ? 3 : 0,
                      strokeDashed: false,
                      borderRadius: 4,
                      uid: `lib_${sh.kind}`,
                    });
                    return (
                      <button
                        key={sh.kind}
                        type="button"
                        onClick={() => onAddShape(sh.kind)}
                        title={`Add ${sh.label}`}
                        className="p-2.5 rounded-lg bg-[#1A1D26] hover:bg-[#232734] border border-[#252833] hover:border-[#3B82F6] flex flex-col items-center gap-1.5 transition-colors cursor-pointer"
                      >
                        <div
                          className="w-8 h-8 flex items-center justify-center overflow-hidden shrink-0"
                          dangerouslySetInnerHTML={{ __html: previewSvg }}
                        />
                        <span className="text-[10px] text-[#A2AAB9] truncate w-full text-center">
                          {sh.label}
                        </span>
                      </button>
                    );
                  })}
                </div>
              </div>

              <div>
                <h3 className="text-xs font-semibold text-[#D6DAE4] mb-2.5">
                  Editorial Vector Marks
                </h3>
                <div className="grid grid-cols-3 gap-2">
                  {STICKER_LIBRARY.map((st) => {
                    const svg = buildStickerSvgMarkup({
                      kind: st.kind,
                      color: '#E6E9F0',
                      secondaryColor: '#60A5FA',
                      strokeWidth: 2.5,
                    });
                    return (
                      <button
                        key={st.kind}
                        type="button"
                        onClick={() => onAddSticker(st.kind)}
                        title={`Add ${st.label}`}
                        className="p-2.5 rounded-lg bg-[#1A1D26] hover:bg-[#232734] border border-[#252833] hover:border-[#3B82F6] flex flex-col items-center gap-1.5 transition-colors cursor-pointer"
                      >
                        <div className="w-9 h-9" dangerouslySetInnerHTML={{ __html: svg }} />
                        <span className="text-[10px] text-[#A2AAB9] truncate w-full text-center">
                          {st.label}
                        </span>
                      </button>
                    );
                  })}
                </div>
              </div>
            </div>
          )}

          {/* PHOTOS TAB */}
          {activeTab === 'photos' && (
            <div className="space-y-4">
              <input
                ref={fileInputRef}
                type="file"
                accept="image/*"
                onChange={handleUploadFile}
                className="hidden"
              />
              <button
                type="button"
                onClick={() => fileInputRef.current?.click()}
                className="w-full py-3 px-4 rounded-lg border border-dashed border-[#363C4D] hover:border-[#3B82F6] bg-[#191C24] hover:bg-[#1E2330] text-[#E2E6F0] text-xs font-semibold flex items-center justify-center gap-2 transition-colors cursor-pointer"
              >
                <Upload className="w-4 h-4 text-[#60A5FA]" />
                <span>Upload Your Photo</span>
              </button>

              <div>
                <h3 className="text-xs font-semibold text-[#D6DAE4] mb-2.5">
                  Studio Photography Library
                </h3>
                <div className="grid grid-cols-2 gap-2.5">
                  {STUDIO_PHOTOS.map((photo) => (
                    <div
                      key={photo.id}
                      className="rounded-lg overflow-hidden border border-[#252833] bg-[#191C24] group"
                    >
                      <div className="aspect-[3/4] relative overflow-hidden">
                        <img
                          src={photo.src}
                          alt={photo.title}
                          referrerPolicy="no-referrer"
                          className="w-full h-full object-cover"
                        />
                        <div className="absolute inset-x-0 bottom-0 p-1.5 bg-gradient-to-t from-black/90 via-black/60 to-transparent flex flex-col gap-1">
                          <span className="text-[10px] font-medium text-white truncate">
                            {photo.title}
                          </span>
                          <div className="flex gap-1">
                            <button
                              type="button"
                              onClick={() => onAddPhoto(photo.src, photo.title, false)}
                              className="flex-1 py-1 rounded bg-[#2563EB] hover:bg-[#1D4ED8] text-[10px] font-semibold text-white cursor-pointer"
                            >
                              Add
                            </button>
                            <button
                              type="button"
                              onClick={() => onAddPhoto(photo.src, photo.title, true)}
                              className="flex-1 py-1 rounded bg-[#232734] hover:bg-[#2F3547] text-[10px] font-medium text-[#E2E6F0] cursor-pointer"
                            >
                              Backdrop
                            </button>
                          </div>
                        </div>
                      </div>
                    </div>
                  ))}
                </div>
              </div>
            </div>
          )}

          {/* BACKGROUND & TEXTURES TAB */}
          {activeTab === 'background' && (
            <div className="space-y-5">
              <div>
                <label className="block text-xs font-semibold text-[#D6DAE4] mb-2">
                  Fill Mode
                </label>
                <div className="grid grid-cols-3 gap-1 p-1 rounded-lg bg-[#101218] border border-[#222530]">
                  {(
                    [
                      ['solid', 'Solid'],
                      ['linear-gradient', 'Linear'],
                      ['radial-gradient', 'Radial'],
                    ] as Array<[BackgroundType, string]>
                  ).map(([val, lbl]) => (
                    <button
                      key={val}
                      type="button"
                      onClick={() => onUpdateBackground({ type: val })}
                      className={`py-1.5 rounded text-[11px] font-medium transition-colors cursor-pointer ${
                        background.type === val
                          ? 'bg-[#2563EB] text-white'
                          : 'text-[#9AA2B4] hover:text-white'
                      }`}
                    >
                      {lbl}
                    </button>
                  ))}
                </div>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <label className="space-y-1.5">
                  <span className="text-[11px] text-[#9AA2B4]">Primary Color</span>
                  <div className="flex items-center gap-2 bg-[#1A1D26] border border-[#272B38] rounded-md px-2 py-1.5">
                    <input
                      type="color"
                      value={background.color1}
                      onChange={(e) => onUpdateBackground({ color1: e.target.value })}
                      className="w-5 h-5 rounded cursor-pointer bg-transparent border-0 p-0"
                    />
                    <span className="text-[11px] font-mono uppercase text-[#D6DAE4]">
                      {background.color1}
                    </span>
                  </div>
                </label>

                {background.type !== 'solid' && (
                  <label className="space-y-1.5">
                    <span className="text-[11px] text-[#9AA2B4]">Secondary Color</span>
                    <div className="flex items-center gap-2 bg-[#1A1D26] border border-[#272B38] rounded-md px-2 py-1.5">
                      <input
                        type="color"
                        value={background.color2}
                        onChange={(e) => onUpdateBackground({ color2: e.target.value })}
                        className="w-5 h-5 rounded cursor-pointer bg-transparent border-0 p-0"
                      />
                      <span className="text-[11px] font-mono uppercase text-[#D6DAE4]">
                        {background.color2}
                      </span>
                    </div>
                  </label>
                )}
              </div>

              {background.type === 'linear-gradient' && (
                <label className="block space-y-1.5">
                  <div className="flex justify-between text-[11px]">
                    <span className="text-[#9AA2B4]">Gradient Angle</span>
                    <span className="font-mono tabular-nums text-[#E2E6F0]">
                      {background.gradientAngle}°
                    </span>
                  </div>
                  <input
                    type="range"
                    min={0}
                    max={360}
                    value={background.gradientAngle}
                    onChange={(e) =>
                      onUpdateBackground({ gradientAngle: Number(e.target.value) })
                    }
                    className="w-full studio-slider"
                  />
                </label>
              )}

              <div>
                <h3 className="text-xs font-semibold text-[#D6DAE4] mb-2">Studio Gradients</h3>
                <div className="grid grid-cols-3 gap-2">
                  {GRADIENT_PRESETS.map((g) => (
                    <button
                      key={g.id}
                      type="button"
                      onClick={() =>
                        onUpdateBackground({
                          type: 'linear-gradient',
                          color1: g.color1,
                          color2: g.color2,
                          gradientAngle: g.angle,
                        })
                      }
                      title={g.name}
                      className="h-11 rounded-md border border-[#2A2E3B] hover:border-white transition-colors cursor-pointer"
                      style={{
                        background: `linear-gradient(${g.angle}deg, ${g.color1}, ${g.color2})`,
                      }}
                    />
                  ))}
                </div>
              </div>

              <div className="pt-2 border-t border-[#222530] space-y-3">
                <h3 className="text-xs font-semibold text-[#D6DAE4]">Print Texture & Finish</h3>
                <div className="grid grid-cols-2 gap-1.5">
                  {(
                    [
                      ['none', 'Clean'],
                      ['film-grain', 'Film Grain'],
                      ['paper-fiber', 'Cotton Paper'],
                      ['halftone', 'Halftone Dots'],
                      ['swiss-grid', 'Swiss Grid'],
                    ] as Array<[TextureOverlayKind, string]>
                  ).map(([kind, label]) => (
                    <button
                      key={kind}
                      type="button"
                      onClick={() =>
                        onUpdateBackground({
                          texture: kind,
                          textureIntensity:
                            kind === 'none'
                              ? 0
                              : Math.max(20, background.textureIntensity || 24),
                        })
                      }
                      className={`py-1.5 px-2.5 rounded text-[11px] font-medium border transition-colors text-left cursor-pointer ${
                        background.texture === kind
                          ? 'bg-[#2563EB]/20 border-[#2563EB] text-white'
                          : 'bg-[#1A1D26] border-[#252833] text-[#A2AAB9] hover:text-white'
                      }`}
                    >
                      {label}
                    </button>
                  ))}
                </div>

                {background.texture !== 'none' && (
                  <label className="block space-y-1.5">
                    <div className="flex justify-between text-[11px]">
                      <span className="text-[#9AA2B4]">Texture Strength</span>
                      <span className="font-mono tabular-nums text-[#E2E6F0]">
                        {background.textureIntensity}%
                      </span>
                    </div>
                    <input
                      type="range"
                      min={0}
                      max={100}
                      value={background.textureIntensity}
                      onChange={(e) =>
                        onUpdateBackground({ textureIntensity: Number(e.target.value) })
                      }
                      className="w-full studio-slider"
                    />
                  </label>
                )}

                <label className="block space-y-1.5">
                  <div className="flex justify-between text-[11px]">
                    <span className="text-[#9AA2B4]">Lens Vignette</span>
                    <span className="font-mono tabular-nums text-[#E2E6F0]">
                      {background.vignette}%
                    </span>
                  </div>
                  <input
                    type="range"
                    min={0}
                    max={100}
                    value={background.vignette}
                    onChange={(e) => onUpdateBackground({ vignette: Number(e.target.value) })}
                    className="w-full studio-slider"
                  />
                </label>
              </div>

              <div className="pt-2 border-t border-[#222530] space-y-2.5">
                <h3 className="text-xs font-semibold text-[#D6DAE4]">One-Click Color Harmonies</h3>
                <div className="space-y-2">
                  {COLOR_PALETTES.map((pal) => (
                    <button
                      key={pal.id}
                      type="button"
                      onClick={() => onApplyPaletteToPoster(pal.colors)}
                      className="w-full p-2 rounded-lg bg-[#1A1D26] hover:bg-[#222633] border border-[#252833] flex items-center justify-between gap-2 transition-colors cursor-pointer"
                    >
                      <span className="text-[11px] font-medium text-[#D6DAE4]">{pal.name}</span>
                      <div className="flex items-center gap-1">
                        {pal.colors.map((c, idx) => (
                          <span
                            key={`${pal.id}-${idx}`}
                            className="w-4 h-4 rounded-xs border border-white/15"
                            style={{ backgroundColor: c }}
                          />
                        ))}
                      </div>
                    </button>
                  ))}
                </div>
              </div>
            </div>
          )}

          {/* LAYERS TAB */}
          {activeTab === 'layers' && (
            <div className="space-y-1.5">
              {reversedLayers.length === 0 ? (
                <div className="py-10 text-center text-xs text-[#8E96A8]">
                  No layers yet. Add text, shapes, or photos from the left rail.
                </div>
              ) : (
                reversedLayers.map((layer) => {
                  const isSelected = layer.id === selectedLayerId;
                  return (
                    <div
                      key={layer.id}
                      className={`group rounded-md border px-2.5 py-2 flex items-center gap-2 transition-colors ${
                        isSelected
                          ? 'bg-[#1D2538] border-[#2563EB]'
                          : 'bg-[#191C24] border-[#242733] hover:border-[#34394A]'
                      }`}
                    >
                      <button
                        type="button"
                        onClick={() => onSelectLayer(layer.id)}
                        className="flex-1 min-w-0 text-left flex items-center gap-2 cursor-pointer"
                      >
                        <span className="text-[10px] font-mono uppercase text-[#8E96A8] w-7 shrink-0">
                          {layer.type === 'text'
                            ? 'TXT'
                            : layer.type === 'image'
                              ? 'IMG'
                              : layer.type === 'shape'
                                ? 'SHP'
                                : 'SVG'}
                        </span>
                        <span
                          className={`text-xs font-medium truncate ${
                            layer.visible ? 'text-[#E6E9F0]' : 'text-[#6C7385] line-through'
                          }`}
                        >
                          {layer.name}
                        </span>
                      </button>

                      <div className="flex items-center gap-0.5 shrink-0">
                        <button
                          type="button"
                          onClick={() => onReorderLayer(layer.id, 'up')}
                          aria-label={`Move ${layer.name} up`}
                          title="Move Forward"
                          className="h-6 w-6 inline-flex items-center justify-center rounded text-[#8E96A8] hover:text-white hover:bg-[#272C3A]"
                        >
                          <ArrowUp className="w-3 h-3" />
                        </button>
                        <button
                          type="button"
                          onClick={() => onReorderLayer(layer.id, 'down')}
                          aria-label={`Move ${layer.name} down`}
                          title="Move Backward"
                          className="h-6 w-6 inline-flex items-center justify-center rounded text-[#8E96A8] hover:text-white hover:bg-[#272C3A]"
                        >
                          <ArrowDown className="w-3 h-3" />
                        </button>
                        <button
                          type="button"
                          onClick={() => onToggleVisibility(layer.id)}
                          aria-label={`Toggle visibility for ${layer.name}`}
                          className="h-6 w-6 inline-flex items-center justify-center rounded text-[#8E96A8] hover:text-white hover:bg-[#272C3A]"
                        >
                          {layer.visible ? (
                            <Eye className="w-3.5 h-3.5" />
                          ) : (
                            <EyeOff className="w-3.5 h-3.5 text-[#586073]" />
                          )}
                        </button>
                        <button
                          type="button"
                          onClick={() => onToggleLock(layer.id)}
                          aria-label={`Toggle lock for ${layer.name}`}
                          className="h-6 w-6 inline-flex items-center justify-center rounded text-[#8E96A8] hover:text-white hover:bg-[#272C3A]"
                        >
                          {layer.locked ? (
                            <Lock className="w-3.5 h-3.5 text-[#F59E0B]" />
                          ) : (
                            <Unlock className="w-3.5 h-3.5" />
                          )}
                        </button>
                        <button
                          type="button"
                          onClick={() => onDuplicateLayer(layer.id)}
                          aria-label={`Duplicate ${layer.name}`}
                          className="h-6 w-6 inline-flex items-center justify-center rounded text-[#8E96A8] hover:text-white hover:bg-[#272C3A]"
                        >
                          <Copy className="w-3 h-3" />
                        </button>
                        <button
                          type="button"
                          onClick={() => onDeleteLayer(layer.id)}
                          aria-label={`Delete ${layer.name}`}
                          className="h-6 w-6 inline-flex items-center justify-center rounded text-[#C86D6D] hover:text-[#FCA5A5] hover:bg-[#3A1E24]"
                        >
                          <Trash2 className="w-3 h-3" />
                        </button>
                      </div>
                    </div>
                  );
                })
              )}
            </div>
          )}
        </div>
      </div>
    </aside>
  );
};
