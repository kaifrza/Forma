import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  ArrowDown,
  ArrowUp,
  Copy,
  Grid,
  Lock,
  Magnet,
  Maximize,
  Minus,
  Plus,
  RotateCw,
  Trash2,
  Unlock,
  Frame,
} from 'lucide-react';
import type {
  ImageLayer,
  PosterDocument,
  PosterLayer,
  ShapeLayer,
  SnapGuide,
  StickerLayer,
  TextLayer,
} from '../types/poster';
import { buildCssFilterString, computeSnapGuides } from '../utils/posterEngine';
import { buildShapeSvgMarkup, buildStickerSvgMarkup } from '../utils/vectorShapes';

interface CanvasStageProps {
  doc: PosterDocument;
  selectedLayerId: string | null;
  zoom: number;
  autoFitSignal: number;
  showGrid: boolean;
  showSafeMargins: boolean;
  snapEnabled: boolean;
  onSelectLayer: (id: string | null) => void;
  onUpdateLayerLive: (id: string, patch: Partial<PosterLayer>) => void;
  onCommitLayerUpdate: (id: string, patch: Partial<PosterLayer>) => void;
  onDuplicateLayer: (id: string) => void;
  onDeleteLayer: (id: string) => void;
  onReorderLayer: (id: string, dir: 'up' | 'down') => void;
  onZoomChange: (zoom: number) => void;
  onToggleGrid: () => void;
  onToggleSafeMargins: () => void;
  onToggleSnap: () => void;
}

type ResizeHandle = 'nw' | 'n' | 'ne' | 'e' | 'se' | 's' | 'sw' | 'w';

interface DragSession {
  mode: 'move' | 'resize' | 'rotate';
  layerId: string;
  handle?: ResizeHandle;
  startClientX: number;
  startClientY: number;
  origX: number;
  origY: number;
  origW: number;
  origH: number;
  origRotation: number;
  centerX: number;
  centerY: number;
  moved: boolean;
  latestPatch: Partial<PosterLayer>;
}

const NOISE_SVG_DATA_URI = `url("data:image/svg+xml,%3Csvg viewBox='0 0 200 200' xmlns='http://www.w3.org/2000/svg'%3E%3Cfilter id='n'%3E%3CfeTurbulence type='fractalNoise' baseFrequency='0.85' numOctaves='3' stitchTiles='stitch'/%3E%3C/filter%3E%3Crect width='100%25' height='100%25' filter='url(%23n)'/%3E%3C/svg%3E")`;

export const CanvasStage: React.FC<CanvasStageProps> = ({
  doc,
  selectedLayerId,
  zoom,
  autoFitSignal,
  showGrid,
  showSafeMargins,
  snapEnabled,
  onSelectLayer,
  onUpdateLayerLive,
  onCommitLayerUpdate,
  onDuplicateLayer,
  onDeleteLayer,
  onReorderLayer,
  onZoomChange,
  onToggleGrid,
  onToggleSafeMargins,
  onToggleSnap,
}) => {
  const viewportRef = useRef<HTMLDivElement>(null);
  const artboardRef = useRef<HTMLDivElement>(null);
  const dragRef = useRef<DragSession | null>(null);
  const [snapGuides, setSnapGuides] = useState<SnapGuide[]>([]);
  const [editingTextId, setEditingTextId] = useState<string | null>(null);
  const [liveAngle, setLiveAngle] = useState<number | null>(null);

  // Auto-fit artboard neatly within available viewport space
  const fitToViewport = () => {
    const vp = viewportRef.current;
    if (!vp) return;
    const availW = Math.max(260, vp.clientWidth - 72);
    const availH = Math.max(260, vp.clientHeight - 96);
    const ratio = Math.min(availW / doc.width, availH / doc.height, 0.92);
    onZoomChange(Math.max(0.18, Number(ratio.toFixed(3))));
  };

  useEffect(() => {
    fitToViewport();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [doc.width, doc.height, autoFitSignal]);

  useEffect(() => {
    const onResize = () => fitToViewport();
    window.addEventListener('resize', onResize);
    return () => window.removeEventListener('resize', onResize);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [doc.width, doc.height]);

  const selectedLayer = useMemo(
    () => doc.layers.find((l) => l.id === selectedLayerId) ?? null,
    [doc.layers, selectedLayerId]
  );

  // Clear inline editing when selection changes
  useEffect(() => {
    if (editingTextId && editingTextId !== selectedLayerId) {
      setEditingTextId(null);
    }
  }, [selectedLayerId, editingTextId]);

  // Global pointer move / up handler for smooth dragging, resizing, and rotating
  useEffect(() => {
    const handlePointerMove = (e: PointerEvent) => {
      const s = dragRef.current;
      if (!s) return;

      const dx = (e.clientX - s.startClientX) / zoom;
      const dy = (e.clientY - s.startClientY) / zoom;

      if (Math.abs(dx) > 1 || Math.abs(dy) > 1) {
        s.moved = true;
      }

      if (s.mode === 'move') {
        const rawX = Math.round(s.origX + dx);
        const rawY = Math.round(s.origY + dy);

        if (snapEnabled && !e.altKey) {
          const snapped = computeSnapGuides(
            { id: s.layerId, x: rawX, y: rawY, width: s.origW, height: s.origH },
            doc.layers,
            doc.width,
            doc.height,
            9,
            60
          );
          setSnapGuides(snapped.guides);
          s.latestPatch = { x: snapped.x, y: snapped.y };
          onUpdateLayerLive(s.layerId, s.latestPatch);
        } else {
          setSnapGuides([]);
          s.latestPatch = { x: rawX, y: rawY };
          onUpdateLayerLive(s.layerId, s.latestPatch);
        }
      } else if (s.mode === 'resize' && s.handle) {
        let x = s.origX;
        let y = s.origY;
        let w = s.origW;
        let h = s.origH;
        const minSize = 24;

        if (s.handle.includes('e')) {
          w = Math.max(minSize, Math.round(s.origW + dx));
        }
        if (s.handle.includes('s')) {
          h = Math.max(minSize, Math.round(s.origH + dy));
        }
        if (s.handle.includes('w')) {
          const nextW = Math.max(minSize, Math.round(s.origW - dx));
          x = Math.round(s.origX + (s.origW - nextW));
          w = nextW;
        }
        if (s.handle.includes('n')) {
          const nextH = Math.max(minSize, Math.round(s.origH - dy));
          y = Math.round(s.origY + (s.origH - nextH));
          h = nextH;
        }

        // Shift key locks aspect ratio for corner handles
        if (e.shiftKey && s.handle.length === 2 && s.origW > 0 && s.origH > 0) {
          const aspect = s.origW / s.origH;
          h = Math.max(minSize, Math.round(w / aspect));
        }

        s.latestPatch = { x, y, width: w, height: h };
        onUpdateLayerLive(s.layerId, s.latestPatch);
      } else if (s.mode === 'rotate') {
        const angleRad = Math.atan2(e.clientY - s.centerY, e.clientX - s.centerX);
        let deg = Math.round((angleRad * 180) / Math.PI + 90);
        if (e.shiftKey) {
          deg = Math.round(deg / 15) * 15;
        }
        if (deg > 180) deg -= 360;
        if (deg < -180) deg += 360;
        setLiveAngle(deg);
        s.latestPatch = { rotation: deg };
        onUpdateLayerLive(s.layerId, s.latestPatch);
      }
    };

    const handlePointerUp = () => {
      const s = dragRef.current;
      if (!s) return;
      dragRef.current = null;
      setSnapGuides([]);
      setLiveAngle(null);
      if (s.moved && Object.keys(s.latestPatch).length > 0) {
        onCommitLayerUpdate(s.layerId, s.latestPatch);
      }
    };

    window.addEventListener('pointermove', handlePointerMove);
    window.addEventListener('pointerup', handlePointerUp);
    return () => {
      window.removeEventListener('pointermove', handlePointerMove);
      window.removeEventListener('pointerup', handlePointerUp);
    };
  }, [doc.layers, doc.width, doc.height, zoom, snapEnabled, onUpdateLayerLive, onCommitLayerUpdate]);

  const startMove = (e: React.PointerEvent, layer: PosterLayer) => {
    e.stopPropagation();
    onSelectLayer(layer.id);
    if (layer.locked || editingTextId === layer.id) return;
    dragRef.current = {
      mode: 'move',
      layerId: layer.id,
      startClientX: e.clientX,
      startClientY: e.clientY,
      origX: layer.x,
      origY: layer.y,
      origW: layer.width,
      origH: layer.height,
      origRotation: layer.rotation,
      centerX: 0,
      centerY: 0,
      moved: false,
      latestPatch: {},
    };
  };

  const startResize = (e: React.PointerEvent, layer: PosterLayer, handle: ResizeHandle) => {
    e.stopPropagation();
    if (layer.locked) return;
    dragRef.current = {
      mode: 'resize',
      layerId: layer.id,
      handle,
      startClientX: e.clientX,
      startClientY: e.clientY,
      origX: layer.x,
      origY: layer.y,
      origW: layer.width,
      origH: layer.height,
      origRotation: layer.rotation,
      centerX: 0,
      centerY: 0,
      moved: false,
      latestPatch: {},
    };
  };

  const startRotate = (e: React.PointerEvent, layer: PosterLayer) => {
    e.stopPropagation();
    if (layer.locked || !artboardRef.current) return;
    const rect = artboardRef.current.getBoundingClientRect();
    const centerX = rect.left + (layer.x + layer.width / 2) * zoom;
    const centerY = rect.top + (layer.y + layer.height / 2) * zoom;
    dragRef.current = {
      mode: 'rotate',
      layerId: layer.id,
      startClientX: e.clientX,
      startClientY: e.clientY,
      origX: layer.x,
      origY: layer.y,
      origW: layer.width,
      origH: layer.height,
      origRotation: layer.rotation,
      centerX,
      centerY,
      moved: false,
      latestPatch: {},
    };
  };

  const backgroundStyle = useMemo<React.CSSProperties>(() => {
    const bg = doc.background;
    if (bg.type === 'linear-gradient') {
      return {
        background: `linear-gradient(${bg.gradientAngle}deg, ${bg.color1}, ${bg.color2})`,
      };
    }
    if (bg.type === 'radial-gradient') {
      return {
        background: `radial-gradient(circle at center, ${bg.color1} 0%, ${bg.color2} 85%)`,
      };
    }
    return { backgroundColor: bg.color1 };
  }, [doc.background]);

  const renderLayerContent = (layer: PosterLayer) => {
    if (layer.type === 'image') {
      const imgLayer = layer as ImageLayer;
      const filterStr = buildCssFilterString(imgLayer.filters);
      return (
        <div
          className="w-full h-full relative overflow-hidden"
          style={{
            borderRadius: `${imgLayer.borderRadius}px`,
            border:
              imgLayer.strokeWidth > 0
                ? `${imgLayer.strokeWidth}px solid ${imgLayer.strokeColor}`
                : undefined,
            boxShadow: imgLayer.shadow.enabled
              ? `${imgLayer.shadow.offsetX}px ${imgLayer.shadow.offsetY}px ${imgLayer.shadow.blur}px ${imgLayer.shadow.color}`
              : undefined,
          }}
        >
          <img
            src={imgLayer.src}
            alt={imgLayer.name}
            draggable={false}
            referrerPolicy="no-referrer"
            className="w-full h-full pointer-events-none select-none"
            style={{
              objectFit: imgLayer.objectFit,
              filter: filterStr,
              transform: `scale(${imgLayer.flipX ? -1 : 1}, ${imgLayer.flipY ? -1 : 1})`,
            }}
          />
          {imgLayer.overlayOpacity > 0 && (
            <div
              className="absolute inset-0 pointer-events-none"
              style={{
                backgroundColor: imgLayer.overlayColor,
                opacity: imgLayer.overlayOpacity,
              }}
            />
          )}
        </div>
      );
    }

    if (layer.type === 'shape') {
      const sh = layer as ShapeLayer;
      const svgMarkup = buildShapeSvgMarkup({
        kind: sh.shapeKind,
        width: sh.width,
        height: sh.height,
        fill: sh.fill,
        useGradient: sh.useGradient,
        gradientColor2: sh.gradientColor2,
        gradientAngle: sh.gradientAngle,
        strokeColor: sh.strokeColor,
        strokeWidth: sh.strokeWidth,
        strokeDashed: sh.strokeDashed,
        borderRadius: sh.borderRadius,
        uid: sh.id,
      });
      return (
        <div
          className="w-full h-full pointer-events-none"
          style={{
            filter: sh.shadow.enabled
              ? `drop-shadow(${sh.shadow.offsetX}px ${sh.shadow.offsetY}px ${sh.shadow.blur / 2}px ${sh.shadow.color})`
              : undefined,
          }}
          dangerouslySetInnerHTML={{ __html: svgMarkup }}
        />
      );
    }

    if (layer.type === 'sticker') {
      const st = layer as StickerLayer;
      const svgMarkup = buildStickerSvgMarkup({
        kind: st.stickerKind,
        color: st.color,
        secondaryColor: st.secondaryColor,
        strokeWidth: st.strokeWidth,
      });
      return (
        <div
          className="w-full h-full pointer-events-none"
          style={{
            filter: st.shadow.enabled
              ? `drop-shadow(${st.shadow.offsetX}px ${st.shadow.offsetY}px ${st.shadow.blur / 2}px ${st.shadow.color})`
              : undefined,
          }}
          dangerouslySetInnerHTML={{ __html: svgMarkup }}
        />
      );
    }

    // Text layer
    const t = layer as TextLayer;
    const isEditing = editingTextId === t.id;
    const textShadow = t.shadow.enabled
      ? `${t.shadow.offsetX}px ${t.shadow.offsetY}px ${t.shadow.blur}px ${t.shadow.color}`
      : undefined;

    const textStyle: React.CSSProperties = {
      fontFamily: `"${t.fontFamily}", sans-serif`,
      fontSize: `${t.fontSize}px`,
      fontWeight: t.fontWeight,
      fontStyle: t.fontStyle,
      textTransform: t.textTransform,
      textAlign: t.textAlign,
      lineHeight: t.lineHeight,
      letterSpacing: `${t.letterSpacing}em`,
      whiteSpace: 'pre-wrap',
      wordBreak: 'break-word',
      WebkitTextStroke: t.strokeWidth > 0 ? `${t.strokeWidth}px ${t.strokeColor}` : undefined,
      textShadow: t.useGradient ? undefined : textShadow,
      ...(t.useGradient
        ? {
            backgroundImage: `linear-gradient(${t.gradientAngle}deg, ${t.color}, ${t.gradientColor2})`,
            WebkitBackgroundClip: 'text',
            WebkitTextFillColor: 'transparent',
            filter: t.shadow.enabled
              ? `drop-shadow(${t.shadow.offsetX}px ${t.shadow.offsetY}px ${t.shadow.blur / 2}px ${t.shadow.color})`
              : undefined,
          }
        : { color: t.color }),
    };

    return (
      <div
        className="w-full h-full flex flex-col justify-start"
        style={{
          backgroundColor: t.backgroundColor !== 'transparent' ? t.backgroundColor : undefined,
          padding: t.backgroundColor !== 'transparent' ? `${t.backgroundPadding}px` : undefined,
          borderRadius: t.backgroundColor !== 'transparent' ? `${t.backgroundRadius}px` : undefined,
        }}
      >
        {isEditing ? (
          <textarea
            autoFocus
            value={t.text}
            aria-label={`Edit text for ${t.name}`}
            onChange={(e) => onUpdateLayerLive(t.id, { text: e.target.value })}
            onBlur={(e) => {
              onCommitLayerUpdate(t.id, { text: e.target.value });
              setEditingTextId(null);
            }}
            onPointerDown={(e) => e.stopPropagation()}
            className="w-full h-full bg-transparent outline-none resize-none overflow-hidden"
            style={{
              ...textStyle,
              WebkitTextFillColor: t.color,
              backgroundImage: 'none',
            }}
          />
        ) : (
          <div className="w-full h-full select-none" style={textStyle}>
            {t.text}
          </div>
        )}
      </div>
    );
  };

  const scaledW = Math.round(doc.width * zoom);
  const scaledH = Math.round(doc.height * zoom);

  return (
    <main className="flex-1 flex flex-col min-w-0 min-h-0 relative studio-viewport-grid overflow-hidden">
      {/* Main Artboard Scroll / Center Viewport */}
      <div
        ref={viewportRef}
        onPointerDown={() => {
          onSelectLayer(null);
          setEditingTextId(null);
        }}
        className="flex-1 overflow-auto studio-scroll flex items-center justify-center p-6 sm:p-10 relative"
      >
        <div
          className="relative shrink-0"
          style={{ width: `${scaledW}px`, height: `${scaledH}px` }}
        >
          {/* Floating Contextual Layer Bar above Selected Layer */}
          {selectedLayer && !editingTextId && (
            <div
              onPointerDown={(e) => e.stopPropagation()}
              className="absolute z-40 flex items-center gap-0.5 bg-[#181B23]/95 border border-[#2D3240] rounded-md px-1 py-0.5 shadow-xl backdrop-blur-sm"
              style={{
                left: `${Math.min(
                  Math.max(0, selectedLayer.x * zoom),
                  Math.max(0, scaledW - 180)
                )}px`,
                top: `${Math.max(-42, selectedLayer.y * zoom - 40)}px`,
              }}
            >
              <button
                type="button"
                onClick={() => onDuplicateLayer(selectedLayer.id)}
                aria-label="Duplicate selected layer"
                title="Duplicate (Ctrl+D)"
                className="h-7 w-7 inline-flex items-center justify-center rounded text-[#D0D5E2] hover:text-white hover:bg-[#262B38] transition-colors"
              >
                <Copy className="w-3.5 h-3.5" />
              </button>
              <button
                type="button"
                onClick={() => onReorderLayer(selectedLayer.id, 'up')}
                aria-label="Bring layer forward"
                title="Bring Forward"
                className="h-7 w-7 inline-flex items-center justify-center rounded text-[#D0D5E2] hover:text-white hover:bg-[#262B38] transition-colors"
              >
                <ArrowUp className="w-3.5 h-3.5" />
              </button>
              <button
                type="button"
                onClick={() => onReorderLayer(selectedLayer.id, 'down')}
                aria-label="Send layer backward"
                title="Send Backward"
                className="h-7 w-7 inline-flex items-center justify-center rounded text-[#D0D5E2] hover:text-white hover:bg-[#262B38] transition-colors"
              >
                <ArrowDown className="w-3.5 h-3.5" />
              </button>
              <button
                type="button"
                onClick={() =>
                  onCommitLayerUpdate(selectedLayer.id, { locked: !selectedLayer.locked })
                }
                aria-label={selectedLayer.locked ? 'Unlock layer' : 'Lock layer'}
                title={selectedLayer.locked ? 'Unlock' : 'Lock'}
                className="h-7 w-7 inline-flex items-center justify-center rounded text-[#D0D5E2] hover:text-white hover:bg-[#262B38] transition-colors"
              >
                {selectedLayer.locked ? (
                  <Lock className="w-3.5 h-3.5 text-[#F59E0B]" />
                ) : (
                  <Unlock className="w-3.5 h-3.5" />
                )}
              </button>
              <span className="h-4 w-px bg-[#2D3240] mx-0.5" aria-hidden="true" />
              <button
                type="button"
                onClick={() => onDeleteLayer(selectedLayer.id)}
                aria-label="Delete selected layer"
                title="Delete (Del)"
                className="h-7 w-7 inline-flex items-center justify-center rounded text-[#E57373] hover:text-[#FCA5A5] hover:bg-[#3A1E24] transition-colors"
              >
                <Trash2 className="w-3.5 h-3.5" />
              </button>
            </div>
          )}

          {/* True Scaled Artboard */}
          <div
            ref={artboardRef}
            data-testid="poster-artboard"
            data-layer-count={doc.layers.length}
            data-selected-layer={selectedLayerId ?? ''}
            className="origin-top-left relative shadow-[0_24px_80px_rgba(0,0,0,0.65)] ring-1 ring-white/10 overflow-hidden"
            style={{
              width: `${doc.width}px`,
              height: `${doc.height}px`,
              transform: `scale(${zoom})`,
              ...backgroundStyle,
            }}
          >
            {/* Layers Stack */}
            {doc.layers.map((layer) => {
              if (!layer.visible) return null;
              const isSelected = layer.id === selectedLayerId;

              return (
                <div
                  key={layer.id}
                  data-testid={`canvas-layer-${layer.id}`}
                  onPointerDown={(e) => startMove(e, layer)}
                  onDoubleClick={(e) => {
                    e.stopPropagation();
                    if (layer.type === 'text' && !layer.locked) {
                      onSelectLayer(layer.id);
                      setEditingTextId(layer.id);
                    }
                  }}
                  className={`absolute ${layer.locked ? 'cursor-default' : 'cursor-move'} ${
                    !isSelected ? 'hover:outline hover:outline-2 hover:outline-[#3B82F6]/50' : ''
                  }`}
                  style={{
                    left: `${layer.x}px`,
                    top: `${layer.y}px`,
                    width: `${layer.width}px`,
                    height: `${layer.height}px`,
                    transform: layer.rotation ? `rotate(${layer.rotation}deg)` : undefined,
                    opacity: layer.opacity,
                    mixBlendMode: layer.blendMode,
                  }}
                >
                  {renderLayerContent(layer)}
                </div>
              );
            })}

            {/* Atmospheric Print Texture & Vignette Overlays (non-interactive) */}
            {doc.background.texture !== 'none' && doc.background.textureIntensity > 0 && (
              <div
                className="absolute inset-0 pointer-events-none"
                style={{
                  opacity: (doc.background.textureIntensity / 100) * 0.42,
                  ...(doc.background.texture === 'film-grain' ||
                  doc.background.texture === 'paper-fiber'
                    ? {
                        backgroundImage: NOISE_SVG_DATA_URI,
                        mixBlendMode: 'overlay',
                      }
                    : doc.background.texture === 'halftone'
                      ? {
                          backgroundImage:
                            'radial-gradient(rgba(255,255,255,0.65) 1.5px, transparent 1.5px)',
                          backgroundSize: '14px 14px',
                        }
                      : {
                          backgroundImage:
                            'linear-gradient(to right, rgba(255,255,255,0.4) 1px, transparent 1px), linear-gradient(to bottom, rgba(255,255,255,0.4) 1px, transparent 1px)',
                          backgroundSize: '90px 90px',
                        }),
                }}
              />
            )}

            {doc.background.vignette > 0 && (
              <div
                className="absolute inset-0 pointer-events-none"
                style={{
                  background: `radial-gradient(circle at center, transparent 32%, rgba(0,0,0,${(
                    (doc.background.vignette / 100) *
                    0.85
                  ).toFixed(3)}) 100%)`,
                }}
              />
            )}

            {/* Rule of Thirds Grid Overlay */}
            {showGrid && (
              <div className="absolute inset-0 pointer-events-none">
                <div className="absolute left-1/3 top-0 bottom-0 w-px bg-cyan-400/35" />
                <div className="absolute left-2/3 top-0 bottom-0 w-px bg-cyan-400/35" />
                <div className="absolute top-1/3 left-0 right-0 h-px bg-cyan-400/35" />
                <div className="absolute top-2/3 left-0 right-0 h-px bg-cyan-400/35" />
                <div className="absolute left-1/2 top-0 bottom-0 w-px bg-white/20 border-l border-dashed border-white/25" />
                <div className="absolute top-1/2 left-0 right-0 h-px bg-white/20 border-t border-dashed border-white/25" />
              </div>
            )}

            {/* Safe Margin Guide */}
            {showSafeMargins && (
              <div
                className="absolute pointer-events-none border-2 border-dashed border-amber-400/50"
                style={{ inset: '60px' }}
              />
            )}

            {/* Live Smart Snap Guides */}
            {snapGuides.map((guide, i) =>
              guide.orientation === 'vertical' ? (
                <div
                  key={`vg-${i}`}
                  className="absolute top-0 bottom-0 pointer-events-none bg-[#3B82F6]"
                  style={{ left: `${guide.position}px`, width: `${Math.max(1.5, 1.5 / zoom)}px` }}
                />
              ) : (
                <div
                  key={`hg-${i}`}
                  className="absolute left-0 right-0 pointer-events-none bg-[#3B82F6]"
                  style={{ top: `${guide.position}px`, height: `${Math.max(1.5, 1.5 / zoom)}px` }}
                />
              )
            )}
          </div>

          {/* Unclipped Selection Frame + Precision Resize & Rotate Handles (in screen pixel space) */}
          {selectedLayer && selectedLayer.visible && (
            <div
              className="absolute pointer-events-none z-30"
              style={{
                left: `${selectedLayer.x * zoom}px`,
                top: `${selectedLayer.y * zoom}px`,
                width: `${selectedLayer.width * zoom}px`,
                height: `${selectedLayer.height * zoom}px`,
                transform: selectedLayer.rotation
                  ? `rotate(${selectedLayer.rotation}deg)`
                  : undefined,
              }}
            >
              <div
                className={`absolute inset-0 border-2 ${
                  selectedLayer.locked ? 'border-amber-400/80 border-dashed' : 'border-[#2563EB]'
                }`}
              />

              {!selectedLayer.locked && !editingTextId && (
                <>
                  {/* 8 Resize Handles */}
                  {(
                    [
                      ['nw', '-top-1.5 -left-1.5 cursor-nwse-resize'],
                      ['n', '-top-1.5 left-1/2 -translate-x-1/2 cursor-ns-resize'],
                      ['ne', '-top-1.5 -right-1.5 cursor-nesw-resize'],
                      ['e', 'top-1/2 -right-1.5 -translate-y-1/2 cursor-ew-resize'],
                      ['se', '-bottom-1.5 -right-1.5 cursor-nwse-resize'],
                      ['s', '-bottom-1.5 left-1/2 -translate-x-1/2 cursor-ns-resize'],
                      ['sw', '-bottom-1.5 -left-1.5 cursor-nesw-resize'],
                      ['w', 'top-1/2 -left-1.5 -translate-y-1/2 cursor-ew-resize'],
                    ] as Array<[ResizeHandle, string]>
                  ).map(([handle, posClass]) => (
                    <div
                      key={handle}
                      onPointerDown={(e) => startResize(e, selectedLayer, handle)}
                      className={`absolute pointer-events-auto w-3 h-3 rounded-xs bg-white border-2 border-[#2563EB] shadow-sm ${posClass}`}
                    />
                  ))}

                  {/* Rotation Knob */}
                  <div className="absolute -bottom-9 left-1/2 -translate-x-1/2 flex flex-col items-center pointer-events-auto">
                    <div className="w-px h-3 bg-[#2563EB]" />
                    <button
                      type="button"
                      aria-label="Rotate layer"
                      onPointerDown={(e) => startRotate(e, selectedLayer)}
                      className="w-6 h-6 rounded-full bg-[#181B23] border border-[#2563EB] text-white flex items-center justify-center shadow hover:bg-[#2563EB] transition-colors cursor-grab active:cursor-grabbing"
                    >
                      <RotateCw className="w-3 h-3" />
                    </button>
                    {liveAngle !== null && (
                      <span className="mt-1 px-1.5 py-0.5 rounded bg-[#14161C] text-[10px] font-mono tabular-nums text-white border border-[#2E3342]">
                        {liveAngle}°
                      </span>
                    )}
                  </div>
                </>
              )}
            </div>
          )}
        </div>
      </div>

      {/* Bottom Precision Canvas Control Bar */}
      <div className="h-10 shrink-0 bg-[#14161C] border-t border-[#252833] px-3 sm:px-4 flex items-center justify-between gap-2 sm:gap-4 text-xs text-[#9AA2B4] select-none">
        <div className="flex items-center gap-2 sm:gap-3 min-w-0">
          <span className="hidden sm:inline font-medium text-[#D6DAE4] truncate">
            {doc.formatLabel}
          </span>
          <span className="hidden sm:inline" aria-hidden="true">
            ·
          </span>
          <span className="font-mono tabular-nums whitespace-nowrap text-[#D6DAE4] sm:text-[#9AA2B4]">
            {doc.width} × {doc.height}
            <span className="hidden sm:inline"> px</span>
          </span>
          <span className="hidden md:inline" aria-hidden="true">
            ·
          </span>
          <span className="hidden md:inline font-mono tabular-nums whitespace-nowrap">
            {doc.layers.length} {doc.layers.length === 1 ? 'layer' : 'layers'}
          </span>
        </div>

        <div className="flex items-center gap-1.5 shrink-0">
          <button
            type="button"
            onClick={onToggleSnap}
            aria-pressed={snapEnabled}
            title="Toggle Smart Snap Guides"
            className={`h-7 px-2 inline-flex items-center gap-1.5 rounded text-xs font-medium transition-colors whitespace-nowrap ${
              snapEnabled
                ? 'bg-[#2563EB]/20 text-[#93C5FD]'
                : 'text-[#8E96A8] hover:text-white hover:bg-[#1E222D]'
            }`}
          >
            <Magnet className="w-3.5 h-3.5" />
            <span className="hidden sm:inline">Snap</span>
          </button>

          <button
            type="button"
            onClick={onToggleGrid}
            aria-pressed={showGrid}
            title="Toggle Composition Grid"
            className={`h-7 px-2 inline-flex items-center gap-1.5 rounded text-xs font-medium transition-colors whitespace-nowrap ${
              showGrid
                ? 'bg-[#2563EB]/20 text-[#93C5FD]'
                : 'text-[#8E96A8] hover:text-white hover:bg-[#1E222D]'
            }`}
          >
            <Grid className="w-3.5 h-3.5" />
            <span className="hidden sm:inline">Grid</span>
          </button>

          <button
            type="button"
            onClick={onToggleSafeMargins}
            aria-pressed={showSafeMargins}
            title="Toggle Print Safe Margin Guide"
            className={`h-7 px-2 inline-flex items-center gap-1.5 rounded text-xs font-medium transition-colors whitespace-nowrap ${
              showSafeMargins
                ? 'bg-[#2563EB]/20 text-[#93C5FD]'
                : 'text-[#8E96A8] hover:text-white hover:bg-[#1E222D]'
            }`}
          >
            <Frame className="w-3.5 h-3.5" />
            <span className="hidden lg:inline">Margins</span>
          </button>

          <span className="h-4 w-px bg-[#2A2E3B] mx-1" aria-hidden="true" />

          <button
            type="button"
            onClick={() => onZoomChange(Math.max(0.2, Number((zoom - 0.1).toFixed(2))))}
            aria-label="Zoom out"
            className="h-7 w-7 inline-flex items-center justify-center rounded hover:bg-[#1E222D] text-[#C6CBD8] hover:text-white transition-colors"
          >
            <Minus className="w-3.5 h-3.5" />
          </button>
          <span className="w-11 text-center font-mono tabular-nums text-[#E4E7EF]">
            {Math.round(zoom * 100)}%
          </span>
          <button
            type="button"
            onClick={() => onZoomChange(Math.min(2, Number((zoom + 0.1).toFixed(2))))}
            aria-label="Zoom in"
            className="h-7 w-7 inline-flex items-center justify-center rounded hover:bg-[#1E222D] text-[#C6CBD8] hover:text-white transition-colors"
          >
            <Plus className="w-3.5 h-3.5" />
          </button>
          <button
            type="button"
            onClick={fitToViewport}
            aria-label="Fit poster to screen"
            title="Fit to screen"
            className="h-7 w-7 inline-flex items-center justify-center rounded hover:bg-[#1E222D] text-[#C6CBD8] hover:text-white transition-colors"
          >
            <Maximize className="w-3.5 h-3.5" />
          </button>
        </div>
      </div>
    </main>
  );
};
