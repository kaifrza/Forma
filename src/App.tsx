import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { PanelLeft, SlidersHorizontal, X } from 'lucide-react';
import type {
  HistoryState,
  ImageLayer,
  PosterBackground,
  PosterDocument,
  PosterLayer,
  PosterTemplate,
  ShapeKind,
  ShapeLayer,
  StickerKind,
  StickerLayer,
  TextLayer,
} from './types/poster';
import { instantiateTemplate, POSTER_TEMPLATES } from './data/templates';
import {
  alignLayerOnCanvas,
  createHistory,
  createId,
  DEFAULT_IMAGE_FILTERS,
  duplicateLayerWithOffset,
  pushHistory,
  redoHistory,
  reorderLayer,
  scaleDocumentToFormat,
  undoHistory,
  type AlignCommand,
} from './utils/posterEngine';
import { TopBar } from './components/TopBar';
import { LeftStudioPanel, type StudioTab } from './components/LeftStudioPanel';
import { CanvasStage } from './components/CanvasStage';
import { RightInspector } from './components/RightInspector';
import { ExportModal } from './components/ExportModal';
import { CanvasSizeModal, ProjectsModal } from './components/StudioModals';

const ACTIVE_DOC_STORAGE_KEY = 'forma_studio_active_doc_v1';
const SAVED_PROJECTS_KEY = 'forma_studio_saved_projects_v1';

function loadInitialDocument(): PosterDocument {
  try {
    const raw = localStorage.getItem(ACTIVE_DOC_STORAGE_KEY);
    if (raw) {
      const parsed = JSON.parse(raw) as PosterDocument;
      if (parsed && parsed.width && parsed.height && Array.isArray(parsed.layers)) {
        return parsed;
      }
    }
  } catch {
    // Fallback to flagship default template
  }
  return instantiateTemplate(POSTER_TEMPLATES[0]);
}

function loadSavedProjects(): PosterDocument[] {
  try {
    const raw = localStorage.getItem(SAVED_PROJECTS_KEY);
    if (raw) {
      const parsed = JSON.parse(raw);
      if (Array.isArray(parsed)) return parsed;
    }
  } catch {
    // ignore storage errors
  }
  return [];
}

export default function App() {
  const [history, setHistory] = useState<HistoryState>(() => createHistory(loadInitialDocument()));
  const [selectedLayerId, setSelectedLayerId] = useState<string | null>(null);
  const [activeTab, setActiveTab] = useState<StudioTab>('templates');
  const [zoom, setZoom] = useState<number>(0.48);
  const [autoFitSignal, setAutoFitSignal] = useState<number>(0);
  const [showGrid, setShowGrid] = useState<boolean>(false);
  const [showSafeMargins, setShowSafeMargins] = useState<boolean>(false);
  const [snapEnabled, setSnapEnabled] = useState<boolean>(true);

  const [isExportOpen, setIsExportOpen] = useState(false);
  const [isSizeOpen, setIsSizeOpen] = useState(false);
  const [isProjectsOpen, setIsProjectsOpen] = useState(false);

  const [savedProjects, setSavedProjects] = useState<PosterDocument[]>(() => loadSavedProjects());
  const [justSaved, setJustSaved] = useState(false);

  // Mobile responsive drawers
  const [mobileDrawer, setMobileDrawer] = useState<'none' | 'tools' | 'inspector'>('none');

  const doc = history.present;

  // Auto-save active poster to localStorage
  useEffect(() => {
    try {
      localStorage.setItem(ACTIVE_DOC_STORAGE_KEY, JSON.stringify(doc));
    } catch {
      // Ignore quota errors on very large embedded uploads
    }
  }, [doc]);

  const selectedLayer = useMemo(
    () => doc.layers.find((l) => l.id === selectedLayerId) ?? null,
    [doc.layers, selectedLayerId]
  );

  const commitDoc = useCallback((updater: (prev: PosterDocument) => PosterDocument) => {
    setHistory((prev) => {
      const next = updater(prev.present);
      return pushHistory(prev, { ...next, updatedAt: Date.now() });
    });
  }, []);

  // Live update during pointer drag/resize without spamming undo stack
  const updateLayerLive = useCallback((id: string, patch: Partial<PosterLayer>) => {
    setHistory((prev) => ({
      ...prev,
      present: {
        ...prev.present,
        layers: prev.present.layers.map((l) =>
          l.id === id ? ({ ...l, ...patch } as PosterLayer) : l
        ),
      },
    }));
  }, []);

  const commitLayerUpdate = useCallback(
    (id: string, patch: Partial<PosterLayer>) => {
      commitDoc((prev) => ({
        ...prev,
        layers: prev.layers.map((l) => (l.id === id ? ({ ...l, ...patch } as PosterLayer) : l)),
      }));
    },
    [commitDoc]
  );

  const handleUndo = useCallback(() => setHistory((h) => undoHistory(h)), []);
  const handleRedo = useCallback(() => setHistory((h) => redoHistory(h)), []);

  const handleDuplicateLayer = useCallback(
    (id: string) => {
      const target = doc.layers.find((l) => l.id === id);
      if (!target) return;
      const copy = duplicateLayerWithOffset(target, 28, 28);
      commitDoc((prev) => ({
        ...prev,
        layers: [...prev.layers, copy],
      }));
      setSelectedLayerId(copy.id);
    },
    [doc.layers, commitDoc]
  );

  const handleDeleteLayer = useCallback(
    (id: string) => {
      commitDoc((prev) => ({
        ...prev,
        layers: prev.layers.filter((l) => l.id !== id),
      }));
      setSelectedLayerId((curr) => (curr === id ? null : curr));
    },
    [commitDoc]
  );

  const handleReorderLayer = useCallback(
    (id: string, dir: 'up' | 'down') => {
      commitDoc((prev) => ({
        ...prev,
        layers: reorderLayer(prev.layers, id, dir),
      }));
    },
    [commitDoc]
  );

  const handleAlignLayer = useCallback(
    (id: string, cmd: AlignCommand) => {
      const target = doc.layers.find((l) => l.id === id);
      if (!target) return;
      const pos = alignLayerOnCanvas(target, cmd, doc.width, doc.height, 60);
      commitLayerUpdate(id, pos);
    },
    [doc.layers, doc.width, doc.height, commitLayerUpdate]
  );

  const handleApplyTemplate = useCallback(
    (template: PosterTemplate) => {
      const fresh = instantiateTemplate(template);
      setHistory((prev) => pushHistory(prev, fresh));
      setSelectedLayerId(null);
      setAutoFitSignal((n) => n + 1);
      setMobileDrawer('none');
    },
    []
  );

  const handleAddTextPreset = useCallback(
    (preset: 'headline' | 'subhead' | 'editorial' | 'kicker' | 'badge') => {
      const baseShadow = { enabled: false, color: '#000000', blur: 0, offsetX: 0, offsetY: 0 };
      const isLightBg =
        doc.background.color1.toLowerCase().startsWith('#f') ||
        doc.background.color1.toLowerCase().startsWith('#e');
      const fg = isLightBg ? '#141414' : '#FAF8F5';

      let layer: TextLayer;
      if (preset === 'headline') {
        layer = {
          id: createId('text'),
          name: 'Display Headline',
          type: 'text',
          x: Math.round(doc.width * 0.1),
          y: Math.round(doc.height * 0.2),
          width: Math.round(doc.width * 0.8),
          height: 170,
          rotation: 0,
          opacity: 1,
          visible: true,
          locked: false,
          blendMode: 'normal',
          shadow: baseShadow,
          text: 'BOLD STATEMENT',
          fontFamily: 'Syne',
          fontSize: 112,
          fontWeight: 800,
          fontStyle: 'normal',
          textTransform: 'uppercase',
          textAlign: 'center',
          lineHeight: 0.94,
          letterSpacing: -0.02,
          color: fg,
          useGradient: false,
          gradientColor2: '#60A5FA',
          gradientAngle: 180,
          strokeWidth: 0,
          strokeColor: '#000000',
          backgroundColor: 'transparent',
          backgroundPadding: 0,
          backgroundRadius: 0,
        };
      } else if (preset === 'editorial') {
        layer = {
          id: createId('text'),
          name: 'Editorial Serif',
          type: 'text',
          x: Math.round(doc.width * 0.12),
          y: Math.round(doc.height * 0.35),
          width: Math.round(doc.width * 0.76),
          height: 150,
          rotation: 0,
          opacity: 1,
          visible: true,
          locked: false,
          blendMode: 'normal',
          shadow: baseShadow,
          text: 'Autumn Collection',
          fontFamily: 'Playfair Display',
          fontSize: 96,
          fontWeight: 700,
          fontStyle: 'italic',
          textTransform: 'none',
          textAlign: 'center',
          lineHeight: 1.05,
          letterSpacing: -0.01,
          color: fg,
          useGradient: false,
          gradientColor2: '#E8B05B',
          gradientAngle: 180,
          strokeWidth: 0,
          strokeColor: '#000000',
          backgroundColor: 'transparent',
          backgroundPadding: 0,
          backgroundRadius: 0,
        };
      } else if (preset === 'subhead') {
        layer = {
          id: createId('text'),
          name: 'Event Details',
          type: 'text',
          x: Math.round(doc.width * 0.14),
          y: Math.round(doc.height * 0.72),
          width: Math.round(doc.width * 0.72),
          height: 84,
          rotation: 0,
          opacity: 1,
          visible: true,
          locked: false,
          blendMode: 'normal',
          shadow: baseShadow,
          text: 'SATURDAY 24 DEC · DOORS 20:00',
          fontFamily: 'Oswald',
          fontSize: 44,
          fontWeight: 600,
          fontStyle: 'normal',
          textTransform: 'uppercase',
          textAlign: 'center',
          lineHeight: 1.2,
          letterSpacing: 0.1,
          color: fg,
          useGradient: false,
          gradientColor2: '#ffffff',
          gradientAngle: 90,
          strokeWidth: 0,
          strokeColor: '#000000',
          backgroundColor: 'transparent',
          backgroundPadding: 0,
          backgroundRadius: 0,
        };
      } else if (preset === 'kicker') {
        layer = {
          id: createId('text'),
          name: 'Series Kicker',
          type: 'text',
          x: Math.round(doc.width * 0.15),
          y: 88,
          width: Math.round(doc.width * 0.7),
          height: 44,
          rotation: 0,
          opacity: 0.9,
          visible: true,
          locked: false,
          blendMode: 'normal',
          shadow: baseShadow,
          text: 'EDITION 01 · ARCHIVE SERIES',
          fontFamily: 'Space Mono',
          fontSize: 24,
          fontWeight: 700,
          fontStyle: 'normal',
          textTransform: 'uppercase',
          textAlign: 'center',
          lineHeight: 1.2,
          letterSpacing: 0.22,
          color: fg,
          useGradient: false,
          gradientColor2: '#ffffff',
          gradientAngle: 90,
          strokeWidth: 0,
          strokeColor: '#000000',
          backgroundColor: 'transparent',
          backgroundPadding: 0,
          backgroundRadius: 0,
        };
      } else {
        layer = {
          id: createId('text'),
          name: 'Highlight Tag',
          type: 'text',
          x: Math.round(doc.width * 0.34),
          y: Math.round(doc.height * 0.48),
          width: 340,
          height: 60,
          rotation: 0,
          opacity: 1,
          visible: true,
          locked: false,
          blendMode: 'normal',
          shadow: baseShadow,
          text: 'LIMITED EDITION',
          fontFamily: 'Space Mono',
          fontSize: 24,
          fontWeight: 700,
          fontStyle: 'normal',
          textTransform: 'uppercase',
          textAlign: 'center',
          lineHeight: 1.2,
          letterSpacing: 0.14,
          color: '#0D0E12',
          useGradient: false,
          gradientColor2: '#ffffff',
          gradientAngle: 90,
          strokeWidth: 0,
          strokeColor: '#000000',
          backgroundColor: '#F05A28',
          backgroundPadding: 14,
          backgroundRadius: 4,
        };
      }

      commitDoc((prev) => ({ ...prev, layers: [...prev.layers, layer] }));
      setSelectedLayerId(layer.id);
      setMobileDrawer('none');
    },
    [doc.width, doc.height, doc.background.color1, commitDoc]
  );

  const handleAddShape = useCallback(
    (kind: ShapeKind) => {
      const isLine = kind === 'line';
      const isFrame = kind === 'frame';
      const width = isFrame ? Math.round(doc.width - 96) : isLine ? Math.round(doc.width * 0.7) : 280;
      const height = isFrame ? Math.round(doc.height - 96) : isLine ? 6 : 280;

      const shape: ShapeLayer = {
        id: createId('shape'),
        name: `${kind.charAt(0).toUpperCase() + kind.slice(1)} Shape`,
        type: 'shape',
        shapeKind: kind,
        x: Math.round((doc.width - width) / 2),
        y: Math.round((doc.height - height) / 2),
        width,
        height,
        rotation: 0,
        opacity: 1,
        visible: true,
        locked: false,
        blendMode: 'normal',
        shadow: { enabled: false, color: '#000000', blur: 0, offsetX: 0, offsetY: 0 },
        fill: isFrame ? 'transparent' : '#F05A28',
        useGradient: false,
        gradientColor2: '#2563EB',
        gradientAngle: 135,
        strokeColor: '#F5F7FA',
        strokeWidth: isFrame || isLine ? 4 : 0,
        strokeDashed: false,
        borderRadius: kind === 'rectangle' ? 12 : 0,
      };
      commitDoc((prev) => ({ ...prev, layers: [...prev.layers, shape] }));
      setSelectedLayerId(shape.id);
      setMobileDrawer('none');
    },
    [doc.width, doc.height, commitDoc]
  );

  const handleAddSticker = useCallback(
    (kind: StickerKind) => {
      const size = kind === 'barcode' ? { w: 220, h: 100 } : kind === 'wave-lines' ? { w: 360, h: 120 } : { w: 180, h: 180 };
      const sticker: StickerLayer = {
        id: createId('sticker'),
        name: `${kind.replace('-', ' ')} mark`,
        type: 'sticker',
        stickerKind: kind,
        x: Math.round((doc.width - size.w) / 2),
        y: Math.round((doc.height - size.h) / 2),
        width: size.w,
        height: size.h,
        rotation: 0,
        opacity: 1,
        visible: true,
        locked: false,
        blendMode: 'normal',
        shadow: { enabled: false, color: '#000000', blur: 0, offsetX: 0, offsetY: 0 },
        color: '#F5F7FA',
        secondaryColor: '#F05A28',
        strokeWidth: 2.5,
      };
      commitDoc((prev) => ({ ...prev, layers: [...prev.layers, sticker] }));
      setSelectedLayerId(sticker.id);
      setMobileDrawer('none');
    },
    [doc.width, doc.height, commitDoc]
  );

  const handleAddPhoto = useCallback(
    (src: string, name: string, asFullBackground = false) => {
      const w = asFullBackground ? doc.width : Math.round(doc.width * 0.62);
      const h = asFullBackground ? doc.height : Math.round(doc.height * 0.56);
      const imgLayer: ImageLayer = {
        id: createId('img'),
        name,
        type: 'image',
        src,
        x: asFullBackground ? 0 : Math.round((doc.width - w) / 2),
        y: asFullBackground ? 0 : Math.round((doc.height - h) / 2),
        width: w,
        height: h,
        rotation: 0,
        opacity: 1,
        visible: true,
        locked: false,
        blendMode: 'normal',
        shadow: { enabled: false, color: '#000000', blur: 0, offsetX: 0, offsetY: 0 },
        objectFit: 'cover',
        borderRadius: 0,
        strokeWidth: 0,
        strokeColor: '#ffffff',
        filters: { ...DEFAULT_IMAGE_FILTERS },
        filterPreset: 'original',
        overlayColor: '#000000',
        overlayOpacity: asFullBackground ? 0.2 : 0,
        flipX: false,
        flipY: false,
      };

      commitDoc((prev) => ({
        ...prev,
        layers: asFullBackground ? [imgLayer, ...prev.layers] : [...prev.layers, imgLayer],
      }));
      setSelectedLayerId(imgLayer.id);
      setMobileDrawer('none');
    },
    [doc.width, doc.height, commitDoc]
  );

  const handleUpdateBackground = useCallback(
    (patch: Partial<PosterBackground>) => {
      commitDoc((prev) => ({
        ...prev,
        background: { ...prev.background, ...patch },
      }));
    },
    [commitDoc]
  );

  const handleApplyPaletteToPoster = useCallback(
    (colors: [string, string, string, string, string]) => {
      const [bg1, bg2, accent, textPrimary, textSecondary] = colors;
      commitDoc((prev) => ({
        ...prev,
        background: {
          ...prev.background,
          color1: bg1,
          color2: bg2,
        },
        layers: prev.layers.map((layer, idx) => {
          if (layer.type === 'text') {
            return {
              ...layer,
              color: idx % 2 === 0 ? textPrimary : accent,
              gradientColor2: textSecondary,
            };
          }
          if (layer.type === 'shape') {
            return {
              ...layer,
              fill: layer.fill === 'transparent' ? 'transparent' : accent,
              strokeColor: textPrimary,
            };
          }
          if (layer.type === 'sticker') {
            return {
              ...layer,
              color: accent,
              secondaryColor: textPrimary,
            };
          }
          return layer;
        }),
      }));
    },
    [commitDoc]
  );

  const handleResizeArtboard = useCallback(
    (width: number, height: number, label: string) => {
      commitDoc((prev) => scaleDocumentToFormat(prev, width, height, label));
      setAutoFitSignal((n) => n + 1);
    },
    [commitDoc]
  );

  const handleSaveProject = useCallback(() => {
    const snapshot: PosterDocument = {
      ...JSON.parse(JSON.stringify(doc)),
      id: createId('saved'),
      updatedAt: Date.now(),
    };
    setSavedProjects((prev) => {
      const next = [snapshot, ...prev.slice(0, 19)];
      try {
        localStorage.setItem(SAVED_PROJECTS_KEY, JSON.stringify(next));
      } catch {
        // ignore quota limits
      }
      return next;
    });
    setJustSaved(true);
    setTimeout(() => setJustSaved(false), 1800);
  }, [doc]);

  const handleDeleteSavedProject = useCallback((id: string) => {
    setSavedProjects((prev) => {
      const next = prev.filter((p) => p.id !== id);
      try {
        localStorage.setItem(SAVED_PROJECTS_KEY, JSON.stringify(next));
      } catch {
        // ignore
      }
      return next;
    });
  }, []);

  const handleLoadSavedProject = useCallback((proj: PosterDocument) => {
    const cloned = JSON.parse(JSON.stringify(proj)) as PosterDocument;
    setHistory((prev) => pushHistory(prev, cloned));
    setSelectedLayerId(null);
    setAutoFitSignal((n) => n + 1);
  }, []);

  // Global keyboard shortcuts (Undo, Redo, Delete, Duplicate, Arrow Nudge)
  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      const target = e.target as HTMLElement | null;
      const isEditingInput =
        target &&
        (target.tagName === 'INPUT' ||
          target.tagName === 'TEXTAREA' ||
          target.tagName === 'SELECT' ||
          target.isContentEditable);

      const meta = e.metaKey || e.ctrlKey;

      if (meta && e.key.toLowerCase() === 'z' && !isEditingInput) {
        e.preventDefault();
        if (e.shiftKey) handleRedo();
        else handleUndo();
        return;
      }

      if (meta && e.key.toLowerCase() === 'y' && !isEditingInput) {
        e.preventDefault();
        handleRedo();
        return;
      }

      if (isEditingInput || !selectedLayerId) return;

      if (meta && e.key.toLowerCase() === 'd') {
        e.preventDefault();
        handleDuplicateLayer(selectedLayerId);
        return;
      }

      if (e.key === 'Delete' || e.key === 'Backspace') {
        e.preventDefault();
        handleDeleteLayer(selectedLayerId);
        return;
      }

      if (['ArrowUp', 'ArrowDown', 'ArrowLeft', 'ArrowRight'].includes(e.key)) {
        const layer = doc.layers.find((l) => l.id === selectedLayerId);
        if (!layer || layer.locked) return;
        e.preventDefault();
        const step = e.shiftKey ? 10 : 1;
        const dx = e.key === 'ArrowLeft' ? -step : e.key === 'ArrowRight' ? step : 0;
        const dy = e.key === 'ArrowUp' ? -step : e.key === 'ArrowDown' ? step : 0;
        commitLayerUpdate(selectedLayerId, { x: layer.x + dx, y: layer.y + dy });
      }
    };

    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [
    selectedLayerId,
    doc.layers,
    handleUndo,
    handleRedo,
    handleDuplicateLayer,
    handleDeleteLayer,
    commitLayerUpdate,
  ]);

  return (
    <div className="h-screen w-screen overflow-hidden flex flex-col bg-[#0D0E12] text-[#F2F4F8]">
      <TopBar
        title={doc.title}
        width={doc.width}
        height={doc.height}
        canUndo={history.past.length > 0}
        canRedo={history.future.length > 0}
        savedCount={savedProjects.length}
        justSaved={justSaved}
        onTitleChange={(title) => commitDoc((prev) => ({ ...prev, title }))}
        onUndo={handleUndo}
        onRedo={handleRedo}
        onSaveProject={handleSaveProject}
        onOpenSizeModal={() => setIsSizeOpen(true)}
        onOpenProjectsModal={() => setIsProjectsOpen(true)}
        onOpenExportModal={() => setIsExportOpen(true)}
      />

      {/* Mobile Compact Action Bar (<1024px) */}
      <div className="flex lg:hidden items-center justify-between gap-2 px-3 py-1.5 bg-[#12141B] border-b border-[#252833]">
        <button
          type="button"
          onClick={() => setMobileDrawer((d) => (d === 'tools' ? 'none' : 'tools'))}
          className={`h-8 px-3 rounded-md text-xs font-medium inline-flex items-center gap-1.5 cursor-pointer ${
            mobileDrawer === 'tools'
              ? 'bg-[#2563EB] text-white'
              : 'bg-[#1C1F2A] text-[#D6DAE4]'
          }`}
        >
          <PanelLeft className="w-3.5 h-3.5" />
          <span>Design Tools</span>
        </button>

        <button
          type="button"
          onClick={() => setMobileDrawer((d) => (d === 'inspector' ? 'none' : 'inspector'))}
          className={`h-8 px-3 rounded-md text-xs font-medium inline-flex items-center gap-1.5 cursor-pointer ${
            mobileDrawer === 'inspector'
              ? 'bg-[#2563EB] text-white'
              : 'bg-[#1C1F2A] text-[#D6DAE4]'
          }`}
        >
          <SlidersHorizontal className="w-3.5 h-3.5" />
          <span>{selectedLayer ? 'Edit Layer' : 'Artboard'}</span>
        </button>
      </div>

      {/* Main 3-Pane Studio Workbench */}
      <div className="flex-1 flex min-h-0 relative overflow-hidden">
        {/* Left Tools (Persistent on lg+, Slide-over on mobile/tablet) */}
        <div className="hidden lg:flex h-full shrink-0">
          <LeftStudioPanel
            activeTab={activeTab}
            onTabChange={setActiveTab}
            layers={doc.layers}
            selectedLayerId={selectedLayerId}
            background={doc.background}
            onApplyTemplate={handleApplyTemplate}
            onAddTextPreset={handleAddTextPreset}
            onAddShape={handleAddShape}
            onAddSticker={handleAddSticker}
            onAddPhoto={handleAddPhoto}
            onUpdateBackground={handleUpdateBackground}
            onSelectLayer={setSelectedLayerId}
            onToggleVisibility={(id) => {
              const l = doc.layers.find((x) => x.id === id);
              if (l) commitLayerUpdate(id, { visible: !l.visible });
            }}
            onToggleLock={(id) => {
              const l = doc.layers.find((x) => x.id === id);
              if (l) commitLayerUpdate(id, { locked: !l.locked });
            }}
            onReorderLayer={handleReorderLayer}
            onDuplicateLayer={handleDuplicateLayer}
            onDeleteLayer={handleDeleteLayer}
            onApplyPaletteToPoster={handleApplyPaletteToPoster}
          />
        </div>

        {/* Center Interactive Poster Canvas */}
        <CanvasStage
          doc={doc}
          selectedLayerId={selectedLayerId}
          zoom={zoom}
          autoFitSignal={autoFitSignal}
          showGrid={showGrid}
          showSafeMargins={showSafeMargins}
          snapEnabled={snapEnabled}
          onSelectLayer={setSelectedLayerId}
          onUpdateLayerLive={updateLayerLive}
          onCommitLayerUpdate={commitLayerUpdate}
          onDuplicateLayer={handleDuplicateLayer}
          onDeleteLayer={handleDeleteLayer}
          onReorderLayer={handleReorderLayer}
          onZoomChange={setZoom}
          onToggleGrid={() => setShowGrid((g) => !g)}
          onToggleSafeMargins={() => setShowSafeMargins((m) => !m)}
          onToggleSnap={() => setSnapEnabled((s) => !s)}
        />

        {/* Right Properties Inspector (Persistent on xl+, Slide-over on mobile/tablet) */}
        <div className="hidden lg:flex h-full shrink-0">
          <RightInspector
            doc={doc}
            selectedLayer={selectedLayer}
            onCommitLayer={commitLayerUpdate}
            onAlignLayer={handleAlignLayer}
            onFitImageToCanvas={(id) =>
              commitLayerUpdate(id, { x: 0, y: 0, width: doc.width, height: doc.height, rotation: 0 })
            }
            onOpenSizeModal={() => setIsSizeOpen(true)}
          />
        </div>

        {/* Mobile Overlay Drawers */}
        {mobileDrawer !== 'none' && (
          <div
            className="lg:hidden fixed inset-0 top-[96px] z-40 bg-black/60 flex"
            onClick={() => setMobileDrawer('none')}
          >
            <div
              onClick={(e) => e.stopPropagation()}
              className={`h-full relative flex shadow-2xl ${
                mobileDrawer === 'inspector' ? 'ml-auto' : ''
              }`}
            >
              <button
                type="button"
                aria-label="Close panel"
                onClick={() => setMobileDrawer('none')}
                className="absolute top-2 right-2 z-50 h-7 w-7 rounded bg-[#222633] text-white flex items-center justify-center"
              >
                <X className="w-4 h-4" />
              </button>
              {mobileDrawer === 'tools' ? (
                <LeftStudioPanel
                  activeTab={activeTab}
                  onTabChange={setActiveTab}
                  layers={doc.layers}
                  selectedLayerId={selectedLayerId}
                  background={doc.background}
                  onApplyTemplate={handleApplyTemplate}
                  onAddTextPreset={handleAddTextPreset}
                  onAddShape={handleAddShape}
                  onAddSticker={handleAddSticker}
                  onAddPhoto={handleAddPhoto}
                  onUpdateBackground={handleUpdateBackground}
                  onSelectLayer={(id) => {
                    setSelectedLayerId(id);
                    setMobileDrawer('none');
                  }}
                  onToggleVisibility={(id) => {
                    const l = doc.layers.find((x) => x.id === id);
                    if (l) commitLayerUpdate(id, { visible: !l.visible });
                  }}
                  onToggleLock={(id) => {
                    const l = doc.layers.find((x) => x.id === id);
                    if (l) commitLayerUpdate(id, { locked: !l.locked });
                  }}
                  onReorderLayer={handleReorderLayer}
                  onDuplicateLayer={handleDuplicateLayer}
                  onDeleteLayer={handleDeleteLayer}
                  onApplyPaletteToPoster={handleApplyPaletteToPoster}
                />
              ) : (
                <RightInspector
                  doc={doc}
                  selectedLayer={selectedLayer}
                  onCommitLayer={commitLayerUpdate}
                  onAlignLayer={handleAlignLayer}
                  onFitImageToCanvas={(id) =>
                    commitLayerUpdate(id, {
                      x: 0,
                      y: 0,
                      width: doc.width,
                      height: doc.height,
                      rotation: 0,
                    })
                  }
                  onOpenSizeModal={() => {
                    setMobileDrawer('none');
                    setIsSizeOpen(true);
                  }}
                />
              )}
            </div>
          </div>
        )}
      </div>

      {/* Studio Modals */}
      <ExportModal isOpen={isExportOpen} doc={doc} onClose={() => setIsExportOpen(false)} />

      <CanvasSizeModal
        isOpen={isSizeOpen}
        currentWidth={doc.width}
        currentHeight={doc.height}
        onClose={() => setIsSizeOpen(false)}
        onApplySize={handleResizeArtboard}
      />

      <ProjectsModal
        isOpen={isProjectsOpen}
        currentDoc={doc}
        savedProjects={savedProjects}
        onClose={() => setIsProjectsOpen(false)}
        onLoadProject={handleLoadSavedProject}
        onDeleteProject={handleDeleteSavedProject}
        onImportProjectJson={handleLoadSavedProject}
      />
    </div>
  );
}
