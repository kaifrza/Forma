import test from 'node:test';
import assert from 'node:assert/strict';
import {
  alignLayerOnCanvas,
  buildCssFilterString,
  calculateExportMetadata,
  clamp,
  computeSnapGuides,
  createHistory,
  DEFAULT_IMAGE_FILTERS,
  duplicateLayerWithOffset,
  pushHistory,
  redoHistory,
  reorderLayer,
  scaleDocumentToFormat,
  undoHistory,
  validateCustomDimensions,
} from './posterEngine';
import type { PosterDocument, PosterLayer, TextLayer } from '../types/poster';

function makeTextLayer(id: string, x = 100, y = 100, width = 200, height = 80): TextLayer {
  return {
    id,
    name: `Text ${id}`,
    type: 'text',
    x,
    y,
    width,
    height,
    rotation: 0,
    opacity: 1,
    visible: true,
    locked: false,
    blendMode: 'normal',
    shadow: { enabled: false, color: '#000000', blur: 0, offsetX: 0, offsetY: 0 },
    text: 'HELLO',
    fontFamily: 'Playfair Display',
    fontSize: 64,
    fontWeight: 700,
    fontStyle: 'normal',
    textTransform: 'none',
    textAlign: 'center',
    lineHeight: 1.1,
    letterSpacing: 0,
    color: '#ffffff',
    useGradient: false,
    gradientColor2: '#ffaa00',
    gradientAngle: 90,
    strokeWidth: 0,
    strokeColor: '#000000',
    backgroundColor: 'transparent',
    backgroundPadding: 0,
    backgroundRadius: 0,
  };
}

function makeDoc(layers: PosterLayer[]): PosterDocument {
  return {
    id: 'doc_1',
    title: 'Test Poster',
    width: 1080,
    height: 1440,
    formatLabel: 'Editorial 3:4',
    background: {
      type: 'solid',
      color1: '#111111',
      color2: '#222222',
      gradientAngle: 135,
      texture: 'none',
      textureIntensity: 0,
      vignette: 0,
    },
    layers,
    updatedAt: 1000,
  };
}

test('clamp restricts numbers within bounds and handles NaN', () => {
  assert.equal(clamp(50, 0, 100), 50);
  assert.equal(clamp(-10, 0, 100), 0);
  assert.equal(clamp(150, 0, 100), 100);
  assert.equal(clamp(Number.NaN, 10, 100), 10);
});

test('computeSnapGuides snaps layer to canvas center and emits guide lines', () => {
  const layer = makeTextLayer('l1', 443, 682, 200, 80); // center x = 543 (canvas center 540), center y = 722 (canvas center 720)
  const result = computeSnapGuides(layer, [layer], 1080, 1440, 8);
  assert.equal(result.x, 440);
  assert.equal(result.y, 680);
  assert.equal(result.guides.length, 2);
  assert.deepEqual(result.guides[0], { orientation: 'vertical', position: 540 });
  assert.deepEqual(result.guides[1], { orientation: 'horizontal', position: 720 });
});

test('alignLayerOnCanvas aligns layer to edges and centers accurately', () => {
  const layer = makeTextLayer('l1', 50, 50, 200, 100);
  assert.deepEqual(alignLayerOnCanvas(layer, 'center-h', 1080, 1440), { x: 440, y: 50 });
  assert.deepEqual(alignLayerOnCanvas(layer, 'center-v', 1080, 1440), { x: 50, y: 670 });
  assert.deepEqual(alignLayerOnCanvas(layer, 'right', 1080, 1440, 60), { x: 820, y: 50 });
  assert.deepEqual(alignLayerOnCanvas(layer, 'bottom', 1080, 1440, 60), { x: 50, y: 1280 });
});

test('reorderLayer moves layers up, down, to top, and to bottom', () => {
  const layers = [makeTextLayer('a'), makeTextLayer('b'), makeTextLayer('c')];
  assert.deepEqual(
    reorderLayer(layers, 'a', 'up').map((l) => l.id),
    ['b', 'a', 'c']
  );
  assert.deepEqual(
    reorderLayer(layers, 'c', 'bottom').map((l) => l.id),
    ['c', 'a', 'b']
  );
  assert.deepEqual(
    reorderLayer(layers, 'a', 'top').map((l) => l.id),
    ['b', 'c', 'a']
  );
  assert.deepEqual(
    reorderLayer(layers, 'b', 'down').map((l) => l.id),
    ['b', 'a', 'c']
  );
});

test('duplicateLayerWithOffset creates independent unlocked copy with offset', () => {
  const orig = { ...makeTextLayer('orig', 100, 200), locked: true };
  const dup = duplicateLayerWithOffset(orig, 30, 40);
  assert.notEqual(dup.id, orig.id);
  assert.equal(dup.x, 130);
  assert.equal(dup.y, 240);
  assert.equal(dup.locked, false);
  assert.equal(dup.name, 'Text orig Copy');
});

test('scaleDocumentToFormat proportionally scales layer geometry and font size', () => {
  const doc = makeDoc([makeTextLayer('t1', 100, 200, 400, 100)]);
  const scaled = scaleDocumentToFormat(doc, 540, 720, 'Half Size');
  assert.equal(scaled.width, 540);
  assert.equal(scaled.height, 720);
  const t1 = scaled.layers[0] as TextLayer;
  assert.equal(t1.x, 50);
  assert.equal(t1.y, 100);
  assert.equal(t1.width, 200);
  assert.equal(t1.fontSize, 32);
});

test('calculateExportMetadata computes 4x 300 DPI print dimensions and bleed', () => {
  const meta = calculateExportMetadata(1080, 1440, {
    format: 'png',
    scale: 4,
    quality: 1,
    includeCropMarks: true,
    bleedPx: 36,
    transparentBackground: false,
  });
  assert.equal(meta.pixelWidth, (1080 + 72) * 4);
  assert.equal(meta.pixelHeight, (1440 + 72) * 4);
  assert.equal(meta.dpiLabel, '300 DPI');
});

test('validateCustomDimensions rejects invalid bounds and accepts valid sizes', () => {
  assert.equal(validateCustomDimensions(200, 1000).valid, false);
  assert.equal(validateCustomDimensions(5000, 1000).valid, false);
  assert.equal(validateCustomDimensions(1200, 1600).valid, true);
});

test('buildCssFilterString returns none for defaults and formats active filters', () => {
  assert.equal(buildCssFilterString(DEFAULT_IMAGE_FILTERS), 'none');
  const str = buildCssFilterString({ ...DEFAULT_IMAGE_FILTERS, contrast: 125, grayscale: 100 });
  assert.equal(str, 'contrast(125%) grayscale(100%)');
});

test('history stack supports push, undo, redo, and clears future on new push', () => {
  const doc1 = makeDoc([makeTextLayer('1')]);
  const doc2 = makeDoc([makeTextLayer('1'), makeTextLayer('2')]);
  const doc3 = makeDoc([makeTextLayer('1'), makeTextLayer('2'), makeTextLayer('3')]);

  let h = createHistory(doc1);
  h = pushHistory(h, doc2);
  assert.equal(h.present.layers.length, 2);
  h = undoHistory(h);
  assert.equal(h.present.layers.length, 1);
  assert.equal(h.future.length, 1);
  h = redoHistory(h);
  assert.equal(h.present.layers.length, 2);
  h = undoHistory(h);
  h = pushHistory(h, doc3);
  assert.equal(h.present.layers.length, 3);
  assert.equal(h.future.length, 0);
});
