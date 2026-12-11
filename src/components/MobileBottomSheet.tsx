import React, { useRef } from 'react';
import {
  ArrowDown,
  ArrowUp,
  Copy,
  Image as ImageIcon,
  Layers,
  LayoutTemplate,
  Lock,
  Palette,
  Shapes,
  SlidersHorizontal,
  Trash2,
  Type,
  Unlock,
  X,
} from 'lucide-react';
import type { PosterLayer } from '../types/poster';
import type { StudioTab } from './LeftStudioPanel';
import { hapticTap } from '../utils/nativeBridge';

interface MobileBottomDockProps {
  activeSheet: StudioTab | 'inspector' | null;
  selectedLayer: PosterLayer | null;
  onOpenTab: (tab: StudioTab) => void;
  onOpenInspector: () => void;
  onDuplicateLayer: (id: string) => void;
  onReorderLayer: (id: string, dir: 'up' | 'down') => void;
  onToggleLock: (id: string) => void;
  onDeleteLayer: (id: string) => void;
  onClearSelection: () => void;
}

const MOBILE_TABS: Array<{
  id: StudioTab;
  label: string;
  icon: React.ComponentType<{ className?: string }>;
}> = [
  { id: 'templates', label: 'Templates', icon: LayoutTemplate },
  { id: 'text', label: 'Text', icon: Type },
  { id: 'elements', label: 'Elements', icon: Shapes },
  { id: 'photos', label: 'Photos', icon: ImageIcon },
  { id: 'background', label: 'Backdrop', icon: Palette },
  { id: 'layers', label: 'Layers', icon: Layers },
];

export const MobileBottomDock: React.FC<MobileBottomDockProps> = ({
  activeSheet,
  selectedLayer,
  onOpenTab,
  onOpenInspector,
  onDuplicateLayer,
  onReorderLayer,
  onToggleLock,
  onDeleteLayer,
  onClearSelection,
}) => {
  return (
    <div className="lg:hidden shrink-0 z-30 bg-[#13161E]/95 backdrop-blur-md border-t border-[#242836] pb-safe select-none">
      {/* Contextual Native Action Bar when a layer is selected */}
      {selectedLayer ? (
        <div
          role="toolbar"
          aria-label="Selected layer quick actions"
          className="h-16 px-2 flex items-center gap-1 overflow-x-auto no-scrollbar"
        >
          <button
            type="button"
            onClick={() => {
              hapticTap();
              onOpenInspector();
            }}
            className={`min-h-[44px] px-3.5 rounded-xl flex items-center gap-1.5 text-xs font-semibold shrink-0 native-press cursor-pointer ${
              activeSheet === 'inspector'
                ? 'bg-[#2563EB] text-white'
                : 'bg-[#1F2638] text-[#93C5FD] border border-[#2D3B5E]'
            }`}
          >
            <SlidersHorizontal className="w-4 h-4" />
            <span>Edit</span>
          </button>

          <button
            type="button"
            onClick={() => {
              hapticTap();
              onDuplicateLayer(selectedLayer.id);
            }}
            aria-label="Duplicate layer"
            className="min-h-[44px] min-w-[44px] px-2.5 rounded-xl flex flex-col items-center justify-center gap-0.5 text-[#D2D7E4] hover:bg-[#1E222E] shrink-0 native-press cursor-pointer"
          >
            <Copy className="w-4 h-4" />
            <span className="text-[10px] font-medium">Copy</span>
          </button>

          <button
            type="button"
            onClick={() => {
              hapticTap();
              onReorderLayer(selectedLayer.id, 'up');
            }}
            aria-label="Bring forward"
            className="min-h-[44px] min-w-[44px] px-2.5 rounded-xl flex flex-col items-center justify-center gap-0.5 text-[#D2D7E4] hover:bg-[#1E222E] shrink-0 native-press cursor-pointer"
          >
            <ArrowUp className="w-4 h-4" />
            <span className="text-[10px] font-medium">Front</span>
          </button>

          <button
            type="button"
            onClick={() => {
              hapticTap();
              onReorderLayer(selectedLayer.id, 'down');
            }}
            aria-label="Send backward"
            className="min-h-[44px] min-w-[44px] px-2.5 rounded-xl flex flex-col items-center justify-center gap-0.5 text-[#D2D7E4] hover:bg-[#1E222E] shrink-0 native-press cursor-pointer"
          >
            <ArrowDown className="w-4 h-4" />
            <span className="text-[10px] font-medium">Back</span>
          </button>

          <button
            type="button"
            onClick={() => {
              hapticTap();
              onToggleLock(selectedLayer.id);
            }}
            aria-label={selectedLayer.locked ? 'Unlock layer' : 'Lock layer'}
            className="min-h-[44px] min-w-[44px] px-2.5 rounded-xl flex flex-col items-center justify-center gap-0.5 text-[#D2D7E4] hover:bg-[#1E222E] shrink-0 native-press cursor-pointer"
          >
            {selectedLayer.locked ? (
              <Lock className="w-4 h-4 text-[#F59E0B]" />
            ) : (
              <Unlock className="w-4 h-4" />
            )}
            <span className="text-[10px] font-medium">
              {selectedLayer.locked ? 'Unlock' : 'Lock'}
            </span>
          </button>

          <button
            type="button"
            onClick={() => {
              hapticTap();
              onDeleteLayer(selectedLayer.id);
            }}
            aria-label="Delete layer"
            className="min-h-[44px] min-w-[44px] px-2.5 rounded-xl flex flex-col items-center justify-center gap-0.5 text-[#F87171] hover:bg-[#3A1E24] shrink-0 native-press cursor-pointer"
          >
            <Trash2 className="w-4 h-4" />
            <span className="text-[10px] font-medium">Delete</span>
          </button>

          <button
            type="button"
            onClick={() => {
              hapticTap();
              onClearSelection();
            }}
            aria-label="Done editing layer"
            className="ml-auto min-h-[44px] min-w-[44px] px-2.5 rounded-xl flex items-center justify-center text-[#9AA2B4] hover:text-white shrink-0 native-press cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        </div>
      ) : (
        <nav
          aria-label="Mobile design tools"
          className="h-16 px-1.5 grid grid-cols-6 items-center"
        >
          {MOBILE_TABS.map(({ id, label, icon: Icon }) => {
            const isActive = activeSheet === id;
            return (
              <button
                key={id}
                type="button"
                onClick={() => {
                  hapticTap();
                  onOpenTab(id);
                }}
                aria-current={isActive ? 'page' : undefined}
                className={`min-h-[48px] rounded-xl flex flex-col items-center justify-center gap-1 native-press cursor-pointer ${
                  isActive ? 'text-[#60A5FA]' : 'text-[#9AA2B4] hover:text-white'
                }`}
              >
                <Icon className="w-[20px] h-[20px]" />
                <span className="text-[10px] font-medium leading-none tracking-tight whitespace-nowrap">
                  {label}
                </span>
              </button>
            );
          })}
        </nav>
      )}
    </div>
  );
};

interface MobileBottomSheetProps {
  title: string;
  subtitle?: string;
  onClose: () => void;
  children: React.ReactNode;
}

export const MobileBottomSheet: React.FC<MobileBottomSheetProps> = ({
  title,
  subtitle,
  onClose,
  children,
}) => {
  const dragStartY = useRef<number | null>(null);

  const handleTouchStart = (e: React.TouchEvent) => {
    dragStartY.current = e.touches[0]?.clientY ?? null;
  };

  const handleTouchEnd = (e: React.TouchEvent) => {
    if (dragStartY.current === null) return;
    const endY = e.changedTouches[0]?.clientY ?? dragStartY.current;
    if (endY - dragStartY.current > 48) {
      hapticTap();
      onClose();
    }
    dragStartY.current = null;
  };

  return (
    <div className="lg:hidden fixed inset-x-0 bottom-0 z-40 flex flex-col pointer-events-none">
      {/* Subtle tap-to-dismiss scrim only above sheet, keeping poster visible */}
      <div
        onClick={onClose}
        aria-hidden="true"
        className="fixed inset-0 bg-black/35 pointer-events-auto"
      />

      {/* Native Rounded Bottom Sheet leaving top ~46% poster live & visible */}
      <section
        role="dialog"
        aria-label={title}
        className="relative z-10 pointer-events-auto bg-[#151821] border-t border-[#2B3040] rounded-t-3xl shadow-[0_-18px_50px_rgba(0,0,0,0.65)] max-h-[54dvh] flex flex-col pb-safe animate-sheet-up"
      >
        {/* Drag Handle Header */}
        <div
          onTouchStart={handleTouchStart}
          onTouchEnd={handleTouchEnd}
          className="pt-2.5 pb-2 px-5 border-b border-[#232735] shrink-0"
        >
          <div className="w-10 h-1 bg-[#3A4154] rounded-full mx-auto mb-2.5" />
          <div className="flex items-center justify-between gap-2">
            <div className="flex items-baseline gap-2 min-w-0">
              <h2
                className="text-sm font-bold text-white truncate"
                style={{ fontFamily: 'var(--font-display)' }}
              >
                {title}
              </h2>
              {subtitle && (
                <span className="text-[11px] font-mono tabular-nums text-[#8E96A8] shrink-0">
                  {subtitle}
                </span>
              )}
            </div>
            <button
              type="button"
              onClick={() => {
                hapticTap();
                onClose();
              }}
              aria-label={`Close ${title}`}
              className="h-9 w-9 -mr-1.5 rounded-full bg-[#1E222E] text-[#C6CBD8] hover:text-white flex items-center justify-center native-press cursor-pointer"
            >
              <X className="w-4 h-4" />
            </button>
          </div>
        </div>

        {/* Scrollable Sheet Content */}
        <div className="flex-1 overflow-y-auto studio-scroll p-4">{children}</div>
      </section>
    </div>
  );
};
