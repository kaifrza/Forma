import type { CanvasFormatPreset, ImageFilters, StickerKind, ShapeKind } from '../types/poster';

export interface FontOption {
  name: string;
  category: 'Display' | 'Serif' | 'Sans' | 'Mono' | 'Script';
  weights: number[];
}

export const POSTER_FONTS: FontOption[] = [
  { name: 'Playfair Display', category: 'Serif', weights: [400, 600, 700, 900] },
  { name: 'Syne', category: 'Display', weights: [500, 600, 700, 800] },
  { name: 'Oswald', category: 'Display', weights: [400, 500, 600, 700] },
  { name: 'Bebas Neue', category: 'Display', weights: [400] },
  { name: 'Bricolage Grotesque', category: 'Sans', weights: [400, 500, 600, 700, 800] },
  { name: 'Cormorant Garamond', category: 'Serif', weights: [400, 600, 700] },
  { name: 'Bodoni Moda', category: 'Serif', weights: [400, 600, 700, 900] },
  { name: 'Fraunces', category: 'Serif', weights: [400, 600, 800] },
  { name: 'Archivo Black', category: 'Display', weights: [400] },
  { name: 'Abril Fatface', category: 'Display', weights: [400] },
  { name: 'Plus Jakarta Sans', category: 'Sans', weights: [400, 500, 600, 700, 800] },
  { name: 'Montserrat', category: 'Sans', weights: [400, 600, 700, 800] },
  { name: 'Space Mono', category: 'Mono', weights: [400, 700] },
  { name: 'Caveat', category: 'Script', weights: [500, 700] },
];

export const CANVAS_FORMATS: CanvasFormatPreset[] = [
  { id: 'editorial-3-4', name: 'Editorial Poster', category: 'Print', width: 1080, height: 1440, ratioLabel: '3:4' },
  { id: 'a3-print', name: 'A3 Print (ISO)', category: 'Print', width: 1080, height: 1528, ratioLabel: '1:1.41' },
  { id: 'instagram-4-5', name: 'Instagram Portrait', category: 'Social', width: 1080, height: 1350, ratioLabel: '4:5' },
  { id: 'story-9-16', name: 'Story / Reel Flyer', category: 'Social', width: 1080, height: 1920, ratioLabel: '9:16' },
  { id: 'square-1-1', name: 'Album / Square', category: 'Social', width: 1080, height: 1080, ratioLabel: '1:1' },
  { id: 'widescreen-16-9', name: 'Event Banner', category: 'Display', width: 1600, height: 900, ratioLabel: '16:9' },
];

export interface ColorPalettePreset {
  id: string;
  name: string;
  colors: [string, string, string, string, string];
}

export const COLOR_PALETTES: ColorPalettePreset[] = [
  { id: 'swiss', name: 'Swiss Print', colors: ['#F4F1EA', '#141414', '#E13726', '#1D4ED8', '#D9A026'] },
  { id: 'jazz', name: 'Midnight Brass', colors: ['#0B0B0D', '#1C1814', '#E8B05B', '#F5EFE6', '#946B34'] },
  { id: 'travertine', name: 'Warm Stone', colors: ['#EFEAE2', '#26211D', '#9B7048', '#C9B9A6', '#59483B'] },
  { id: 'concrete', name: 'Brutalist Gallery', colors: ['#121315', '#27292E', '#F7F8FA', '#A1A6B0', '#E5E7EB'] },
  { id: 'indigo', name: 'Nocturne Cobalt', colors: ['#0A0D1A', '#172554', '#3B82F6', '#E0ECFF', '#F59E0B'] },
  { id: 'botanical', name: 'Forest Archive', colors: ['#121D18', '#23382E', '#E8E3D5', '#C29356', '#8DA399'] },
];

export interface GradientPreset {
  id: string;
  name: string;
  color1: string;
  color2: string;
  angle: number;
}

export const GRADIENT_PRESETS: GradientPreset[] = [
  { id: 'obsidian-ember', name: 'Obsidian Ember', color1: '#0D0C10', color2: '#3B2314', angle: 150 },
  { id: 'cobalt-night', name: 'Cobalt Night', color1: '#0A0F24', color2: '#1D4ED8', angle: 140 },
  { id: 'warm-parchment', name: 'Archival Paper', color1: '#F7F3EB', color2: '#E4DAC8', angle: 160 },
  { id: 'vermilion-dusk', name: 'Vermilion Dusk', color1: '#1A0B0E', color2: '#B91C1C', angle: 135 },
  { id: 'emerald-ink', name: 'Emerald Ink', color1: '#081813', color2: '#1C4532', angle: 145 },
  { id: 'champagne-mist', name: 'Champagne Mist', color1: '#231F1D', color2: '#6B5848', angle: 130 },
];

export interface FilterPreset {
  id: string;
  name: string;
  filters: ImageFilters;
}

export const PHOTO_FILTER_PRESETS: FilterPreset[] = [
  {
    id: 'original',
    name: 'Original',
    filters: { brightness: 100, contrast: 100, saturate: 100, grayscale: 0, sepia: 0, hueRotate: 0, blur: 0 },
  },
  {
    id: 'kodak-noir',
    name: 'Kodak Noir',
    filters: { brightness: 96, contrast: 132, saturate: 0, grayscale: 100, sepia: 0, hueRotate: 0, blur: 0 },
  },
  {
    id: 'warm-amber',
    name: 'Warm Amber',
    filters: { brightness: 102, contrast: 112, saturate: 118, grayscale: 0, sepia: 28, hueRotate: -6, blur: 0 },
  },
  {
    id: 'editorial-fade',
    name: 'Editorial Fade',
    filters: { brightness: 106, contrast: 88, saturate: 82, grayscale: 12, sepia: 10, hueRotate: 0, blur: 0 },
  },
  {
    id: 'crisp-chrome',
    name: 'Crisp Chrome',
    filters: { brightness: 104, contrast: 124, saturate: 128, grayscale: 0, sepia: 0, hueRotate: 0, blur: 0 },
  },
  {
    id: 'cool-cinema',
    name: 'Cool Cinema',
    filters: { brightness: 95, contrast: 116, saturate: 92, grayscale: 0, sepia: 0, hueRotate: 14, blur: 0 },
  },
];

export interface StudioPhotoItem {
  id: string;
  title: string;
  category: string;
  src: string;
}

export const STUDIO_PHOTOS: StudioPhotoItem[] = [
  {
    id: 'jazz',
    title: 'Midnight Saxophone',
    category: 'Concert',
    src: '/src/assets/images/poster_concert_jazz_1797019091102.jpg',
  },
  {
    id: 'perfume',
    title: 'Amber Fragrance',
    category: 'Luxury',
    src: '/src/assets/images/poster_luxury_perfume_1797019091051.jpg',
  },
  {
    id: 'architecture',
    title: 'Brutalist Light',
    category: 'Exhibition',
    src: '/src/assets/images/poster_architecture_exhibit_1797019092818.jpg',
  },
  {
    id: 'sneaker',
    title: 'Basalt Sneaker',
    category: 'Commercial',
    src: '/src/assets/images/poster_streetwear_sneaker_1797019093518.jpg',
  },
  {
    id: 'coffee',
    title: 'Artisanal Espresso',
    category: 'Editorial',
    src: '/src/assets/images/poster_coffee_roastery_1797019094099.jpg',
  },
  {
    id: 'bauhaus',
    title: 'Bauhaus Print',
    category: 'Gallery',
    src: '/src/assets/images/poster_abstract_bauhaus_1797019094886.jpg',
  },
];

export const SHAPE_LIBRARY: Array<{ kind: ShapeKind; label: string }> = [
  { kind: 'rectangle', label: 'Rectangle' },
  { kind: 'circle', label: 'Circle' },
  { kind: 'pill', label: 'Capsule' },
  { kind: 'arch', label: 'Arch Window' },
  { kind: 'frame', label: 'Border Frame' },
  { kind: 'line', label: 'Hairline Rule' },
  { kind: 'triangle', label: 'Triangle' },
  { kind: 'diamond', label: 'Diamond' },
  { kind: 'hexagon', label: 'Hexagon' },
  { kind: 'star', label: 'Star' },
];

export const STICKER_LIBRARY: Array<{ kind: StickerKind; label: string }> = [
  { kind: 'starburst', label: 'Starburst Seal' },
  { kind: 'swiss-cross', label: 'Swiss Cross' },
  { kind: 'barcode', label: 'Print Barcode' },
  { kind: 'globe', label: 'Wireframe Globe' },
  { kind: 'arrow-editorial', label: 'Editorial Arrow' },
  { kind: 'spark', label: 'Four-Point Spark' },
  { kind: 'stamp-ring', label: 'Studio Stamp' },
  { kind: 'vinyl', label: 'Vinyl Record' },
  { kind: 'laurel', label: 'Award Laurel' },
  { kind: 'eye-motif', label: 'Gallery Eye' },
  { kind: 'wave-lines', label: 'Sound Waves' },
  { kind: 'qr-grid', label: 'Graphic Matrix' },
];
