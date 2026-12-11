import type {
  ExportSettings,
  HistoryState,
  ImageFilters,
  PosterDocument,
  PosterLayer,
  SnapGuide,
} from '../types/poster';

export const DEFAULT_IMAGE_FILTERS: ImageFilters = {
  brightness: 100,
  contrast: 100,
  saturate: 100,
  grayscale: 0,
  sepia: 0,
  hueRotate: 0,
  blur: 0,
};

export function clamp(value: number, min: number, max: number): number {
  if (Number.isNaN(value)) return min;
  return Math.min(Math.max(value, min), max);
}

export function createId(prefix = 'layer'): string {
  return `${prefix}_${Math.random().toString(36).slice(2, 9)}_${Date.now().toString(36)}`;
}

export function buildCssFilterString(filters: ImageFilters): string {
  const parts: string[] = [];
  if (filters.brightness !== 100) parts.push(`brightness(${filters.brightness}%)`);
  if (filters.contrast !== 100) parts.push(`contrast(${filters.contrast}%)`);
  if (filters.saturate !== 100) parts.push(`saturate(${filters.saturate}%)`);
  if (filters.grayscale > 0) parts.push(`grayscale(${filters.grayscale}%)`);
  if (filters.sepia > 0) parts.push(`sepia(${filters.sepia}%)`);
  if (filters.hueRotate !== 0) parts.push(`hue-rotate(${filters.hueRotate}deg)`);
  if (filters.blur > 0) parts.push(`blur(${filters.blur}px)`);
  return parts.length > 0 ? parts.join(' ') : 'none';
}

export interface SnapResult {
  x: number;
  y: number;
  guides: SnapGuide[];
}

export function computeSnapGuides(
  target: { id: string; x: number; y: number; width: number; height: number },
  allLayers: PosterLayer[],
  canvasWidth: number,
  canvasHeight: number,
  threshold = 8,
  safeMargin = 60
): SnapResult {
  let snappedX = target.x;
  let snappedY = target.y;
  const guides: SnapGuide[] = [];

  const vTargets: number[] = [
    0,
    safeMargin,
    canvasWidth / 2,
    canvasWidth - safeMargin,
    canvasWidth,
  ];
  const hTargets: number[] = [
    0,
    safeMargin,
    canvasHeight / 2,
    canvasHeight - safeMargin,
    canvasHeight,
  ];

  for (const layer of allLayers) {
    if (layer.id === target.id || !layer.visible) continue;
    vTargets.push(layer.x, layer.x + layer.width / 2, layer.x + layer.width);
    hTargets.push(layer.y, layer.y + layer.height / 2, layer.y + layer.height);
  }

  // Check vertical snap points of moving target (left, center, right)
  const targetVPoints = [
    { pos: target.x, offset: 0 },
    { pos: target.x + target.width / 2, offset: target.width / 2 },
    { pos: target.x + target.width, offset: target.width },
  ];

  let bestVDiff = threshold + 1;
  let bestVSnap: { newX: number; guidePos: number } | null = null;
  for (const tp of targetVPoints) {
    for (const ref of vTargets) {
      const diff = Math.abs(tp.pos - ref);
      if (diff <= threshold && diff < bestVDiff) {
        bestVDiff = diff;
        bestVSnap = { newX: ref - tp.offset, guidePos: ref };
      }
    }
  }
  if (bestVSnap) {
    snappedX = Math.round(bestVSnap.newX);
    guides.push({ orientation: 'vertical', position: bestVSnap.guidePos });
  }

  // Check horizontal snap points (top, center, bottom)
  const targetHPoints = [
    { pos: target.y, offset: 0 },
    { pos: target.y + target.height / 2, offset: target.height / 2 },
    { pos: target.y + target.height, offset: target.height },
  ];

  let bestHDiff = threshold + 1;
  let bestHSnap: { newY: number; guidePos: number } | null = null;
  for (const tp of targetHPoints) {
    for (const ref of hTargets) {
      const diff = Math.abs(tp.pos - ref);
      if (diff <= threshold && diff < bestHDiff) {
        bestHDiff = diff;
        bestHSnap = { newY: ref - tp.offset, guidePos: ref };
      }
    }
  }
  if (bestHSnap) {
    snappedY = Math.round(bestHSnap.newY);
    guides.push({ orientation: 'horizontal', position: bestHSnap.guidePos });
  }

  return { x: snappedX, y: snappedY, guides };
}

export type AlignCommand = 'left' | 'center-h' | 'right' | 'top' | 'center-v' | 'bottom';

export function alignLayerOnCanvas(
  layer: PosterLayer,
  command: AlignCommand,
  canvasWidth: number,
  canvasHeight: number,
  margin = 0
): { x: number; y: number } {
  let x = layer.x;
  let y = layer.y;
  switch (command) {
    case 'left':
      x = margin;
      break;
    case 'center-h':
      x = Math.round((canvasWidth - layer.width) / 2);
      break;
    case 'right':
      x = Math.round(canvasWidth - layer.width - margin);
      break;
    case 'top':
      y = margin;
      break;
    case 'center-v':
      y = Math.round((canvasHeight - layer.height) / 2);
      break;
    case 'bottom':
      y = Math.round(canvasHeight - layer.height - margin);
      break;
  }
  return { x, y };
}

export type LayerOrderDirection = 'up' | 'down' | 'top' | 'bottom';

export function reorderLayer(
  layers: PosterLayer[],
  layerId: string,
  direction: LayerOrderDirection
): PosterLayer[] {
  const index = layers.findIndex((l) => l.id === layerId);
  if (index === -1) return layers;

  const copy = [...layers];
  const [item] = copy.splice(index, 1);

  switch (direction) {
    case 'up':
      copy.splice(Math.min(index + 1, copy.length), 0, item);
      break;
    case 'down':
      copy.splice(Math.max(index - 1, 0), 0, item);
      break;
    case 'top':
      copy.push(item);
      break;
    case 'bottom':
      copy.unshift(item);
      break;
  }
  return copy;
}

export function duplicateLayerWithOffset<T extends PosterLayer>(
  layer: T,
  offsetX = 24,
  offsetY = 24
): T {
  const cloned = JSON.parse(JSON.stringify(layer)) as T;
  return {
    ...cloned,
    id: createId(layer.type),
    name: `${layer.name} Copy`,
    x: Math.round(layer.x + offsetX),
    y: Math.round(layer.y + offsetY),
    locked: false,
  };
}

export function scaleDocumentToFormat(
  doc: PosterDocument,
  newWidth: number,
  newHeight: number,
  formatLabel: string
): PosterDocument {
  const scaleX = newWidth / doc.width;
  const scaleY = newHeight / doc.height;
  const uniformScale = Math.min(scaleX, scaleY);

  const scaledLayers = doc.layers.map((layer) => {
    const base = {
      ...layer,
      x: Math.round(layer.x * scaleX),
      y: Math.round(layer.y * scaleY),
      width: Math.max(20, Math.round(layer.width * scaleX)),
      height: Math.max(10, Math.round(layer.height * scaleY)),
    };
    if (base.type === 'text') {
      return {
        ...base,
        fontSize: Math.max(12, Math.round(base.fontSize * uniformScale)),
      };
    }
    return base;
  });

  return {
    ...doc,
    width: newWidth,
    height: newHeight,
    formatLabel,
    layers: scaledLayers,
    updatedAt: Date.now(),
  };
}

export function validateCustomDimensions(
  width: number,
  height: number
): { valid: boolean; error?: string } {
  if (!Number.isFinite(width) || !Number.isFinite(height)) {
    return { valid: false, error: 'Width and height must be valid numbers.' };
  }
  if (width < 300 || height < 300) {
    return { valid: false, error: 'Minimum poster dimension is 300 px.' };
  }
  if (width > 4000 || height > 4000) {
    return { valid: false, error: 'Maximum base artboard dimension is 4000 px.' };
  }
  return { valid: true };
}

export function calculateExportMetadata(
  docWidth: number,
  docHeight: number,
  settings: ExportSettings
): {
  pixelWidth: number;
  pixelHeight: number;
  dpiLabel: string;
  printSizeInches: string;
  megapixels: string;
} {
  const bleedExtra = settings.includeCropMarks ? settings.bleedPx * 2 : 0;
  const pixelWidth = Math.round((docWidth + bleedExtra) * settings.scale);
  const pixelHeight = Math.round((docHeight + bleedExtra) * settings.scale);

  const dpiMap: Record<number, number> = {
    1: 72,
    2: 150,
    3: 240,
    4: 300,
  };
  const dpi = dpiMap[settings.scale] ?? 150;
  const inchesW = (pixelWidth / dpi).toFixed(1);
  const inchesH = (pixelHeight / dpi).toFixed(1);
  const megapixels = ((pixelWidth * pixelHeight) / 1_000_000).toFixed(1);

  return {
    pixelWidth,
    pixelHeight,
    dpiLabel: `${dpi} DPI`,
    printSizeInches: `${inchesW}" × ${inchesH}"`,
    megapixels: `${megapixels} MP`,
  };
}

const MAX_HISTORY = 50;

export function createHistory(initial: PosterDocument): HistoryState {
  return {
    past: [],
    present: initial,
    future: [],
  };
}

export function pushHistory(state: HistoryState, next: PosterDocument): HistoryState {
  const past = [...state.past, state.present];
  if (past.length > MAX_HISTORY) {
    past.shift();
  }
  return {
    past,
    present: next,
    future: [],
  };
}

export function undoHistory(state: HistoryState): HistoryState {
  if (state.past.length === 0) return state;
  const previous = state.past[state.past.length - 1];
  const newPast = state.past.slice(0, -1);
  return {
    past: newPast,
    present: previous,
    future: [state.present, ...state.future],
  };
}

export function redoHistory(state: HistoryState): HistoryState {
  if (state.future.length === 0) return state;
  const next = state.future[0];
  const newFuture = state.future.slice(1);
  return {
    past: [...state.past, state.present],
    present: next,
    future: newFuture,
  };
}
