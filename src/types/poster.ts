export type LayerType = 'text' | 'image' | 'shape' | 'sticker';

export type BlendMode =
  | 'normal'
  | 'multiply'
  | 'screen'
  | 'overlay'
  | 'darken'
  | 'lighten'
  | 'soft-light'
  | 'difference'
  | 'luminosity';

export type ShapeKind =
  | 'rectangle'
  | 'circle'
  | 'pill'
  | 'triangle'
  | 'diamond'
  | 'star'
  | 'hexagon'
  | 'line'
  | 'arch'
  | 'frame';

export type StickerKind =
  | 'starburst'
  | 'swiss-cross'
  | 'barcode'
  | 'globe'
  | 'arrow-editorial'
  | 'spark'
  | 'stamp-ring'
  | 'vinyl'
  | 'laurel'
  | 'eye-motif'
  | 'wave-lines'
  | 'qr-grid';

export type BackgroundType = 'solid' | 'linear-gradient' | 'radial-gradient';

export type TextureOverlayKind = 'none' | 'film-grain' | 'paper-fiber' | 'halftone' | 'swiss-grid';

export interface ShadowConfig {
  enabled: boolean;
  color: string;
  blur: number;
  offsetX: number;
  offsetY: number;
}

export interface ImageFilters {
  brightness: number; // 0 - 200 (default 100)
  contrast: number; // 0 - 200 (default 100)
  saturate: number; // 0 - 200 (default 100)
  grayscale: number; // 0 - 100 (default 0)
  sepia: number; // 0 - 100 (default 0)
  hueRotate: number; // -180 - 180 (default 0)
  blur: number; // 0 - 20 (default 0)
}

export interface BaseLayer {
  id: string;
  name: string;
  type: LayerType;
  x: number;
  y: number;
  width: number;
  height: number;
  rotation: number;
  opacity: number; // 0 - 1
  visible: boolean;
  locked: boolean;
  blendMode: BlendMode;
  shadow: ShadowConfig;
}

export interface TextLayer extends BaseLayer {
  type: 'text';
  text: string;
  fontFamily: string;
  fontSize: number;
  fontWeight: number;
  fontStyle: 'normal' | 'italic';
  textTransform: 'none' | 'uppercase' | 'lowercase';
  textAlign: 'left' | 'center' | 'right';
  lineHeight: number;
  letterSpacing: number; // em units e.g. -0.04 to 0.4
  color: string;
  useGradient: boolean;
  gradientColor2: string;
  gradientAngle: number;
  strokeWidth: number;
  strokeColor: string;
  backgroundColor: string; // 'transparent' or hex
  backgroundPadding: number;
  backgroundRadius: number;
}

export interface ImageLayer extends BaseLayer {
  type: 'image';
  src: string;
  objectFit: 'cover' | 'contain';
  borderRadius: number;
  strokeWidth: number;
  strokeColor: string;
  filters: ImageFilters;
  filterPreset: string;
  overlayColor: string;
  overlayOpacity: number;
  flipX: boolean;
  flipY: boolean;
}

export interface ShapeLayer extends BaseLayer {
  type: 'shape';
  shapeKind: ShapeKind;
  fill: string;
  useGradient: boolean;
  gradientColor2: string;
  gradientAngle: number;
  strokeColor: string;
  strokeWidth: number;
  strokeDashed: boolean;
  borderRadius: number;
}

export interface StickerLayer extends BaseLayer {
  type: 'sticker';
  stickerKind: StickerKind;
  color: string;
  secondaryColor: string;
  strokeWidth: number;
}

export type PosterLayer = TextLayer | ImageLayer | ShapeLayer | StickerLayer;

export interface PosterBackground {
  type: BackgroundType;
  color1: string;
  color2: string;
  color3?: string;
  gradientAngle: number;
  texture: TextureOverlayKind;
  textureIntensity: number; // 0 - 100
  vignette: number; // 0 - 100
}

export interface PosterDocument {
  id: string;
  title: string;
  width: number;
  height: number;
  formatLabel: string;
  background: PosterBackground;
  layers: PosterLayer[];
  updatedAt: number;
}

export interface CanvasFormatPreset {
  id: string;
  name: string;
  category: 'Print' | 'Social' | 'Display';
  width: number;
  height: number;
  ratioLabel: string;
}

export interface PosterTemplate {
  id: string;
  name: string;
  category: 'Concert' | 'Luxury' | 'Exhibition' | 'Commercial' | 'Editorial' | 'Promo';
  description: string;
  previewImage?: string;
  accentColor: string;
  document: Omit<PosterDocument, 'id' | 'updatedAt'>;
}

export interface SnapGuide {
  orientation: 'vertical' | 'horizontal';
  position: number;
}

export type ExportFormat = 'png' | 'jpeg' | 'webp' | 'svg';

export interface ExportSettings {
  format: ExportFormat;
  scale: 1 | 2 | 3 | 4;
  quality: number; // 0.6 - 1.0
  includeCropMarks: boolean;
  bleedPx: number;
  transparentBackground: boolean;
}

export interface HistoryState {
  past: PosterDocument[];
  present: PosterDocument;
  future: PosterDocument[];
}
