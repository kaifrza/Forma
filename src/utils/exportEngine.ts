import { Capacitor } from '@capacitor/core';
import { Directory, Encoding, Filesystem } from '@capacitor/filesystem';
import { Share } from '@capacitor/share';
import type {
  BlendMode,
  ExportSettings,
  ImageLayer,
  PosterDocument,
  PosterLayer,
  ShapeLayer,
  StickerLayer,
  TextLayer,
} from '../types/poster';
import { buildCssFilterString } from './posterEngine';
import { buildShapeSvgMarkup, buildStickerSvgMarkup } from './vectorShapes';

function mapBlendMode(mode: BlendMode): GlobalCompositeOperation {
  switch (mode) {
    case 'normal':
      return 'source-over';
    case 'multiply':
      return 'multiply';
    case 'screen':
      return 'screen';
    case 'overlay':
      return 'overlay';
    case 'darken':
      return 'darken';
    case 'lighten':
      return 'lighten';
    case 'soft-light':
      return 'soft-light';
    case 'difference':
      return 'difference';
    case 'luminosity':
      return 'luminosity';
    default:
      return 'source-over';
  }
}

function loadImage(src: string): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const img = new Image();
    img.crossOrigin = 'anonymous';
    img.onload = () => resolve(img);
    img.onerror = (err) => reject(err);
    img.src = src;
  });
}

function drawRoundedRectPath(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  w: number,
  h: number,
  r: number
) {
  const radius = Math.min(r, w / 2, h / 2);
  ctx.beginPath();
  ctx.moveTo(x + radius, y);
  ctx.arcTo(x + w, y, x + w, y + h, radius);
  ctx.arcTo(x + w, y + h, x, y + h, radius);
  ctx.arcTo(x, y + h, x, y, radius);
  ctx.arcTo(x, y, x + w, y, radius);
  ctx.closePath();
}

function createLinearGradientForAngle(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  w: number,
  h: number,
  angleDeg: number,
  c1: string,
  c2: string
): CanvasGradient {
  const rad = ((angleDeg - 90) * Math.PI) / 180;
  const cx = x + w / 2;
  const cy = y + h / 2;
  const halfDiag = Math.sqrt(w * w + h * h) / 2;
  const x0 = cx - Math.cos(rad) * halfDiag;
  const y0 = cy - Math.sin(rad) * halfDiag;
  const x1 = cx + Math.cos(rad) * halfDiag;
  const y1 = cy + Math.sin(rad) * halfDiag;
  const grad = ctx.createLinearGradient(x0, y0, x1, y1);
  grad.addColorStop(0, c1);
  grad.addColorStop(1, c2);
  return grad;
}

function wrapTextLines(
  ctx: CanvasRenderingContext2D,
  text: string,
  maxWidth: number,
  letterSpacingPx: number
): string[] {
  const paragraphs = text.split('\n');
  const allLines: string[] = [];

  const measureWithSpacing = (str: string): number => {
    if (!str) return 0;
    return ctx.measureText(str).width + Math.max(0, str.length - 1) * letterSpacingPx;
  };

  for (const para of paragraphs) {
    if (!para.trim()) {
      allLines.push('');
      continue;
    }
    const words = para.split(' ');
    let current = words[0] ?? '';
    for (let i = 1; i < words.length; i++) {
      const candidate = `${current} ${words[i]}`;
      if (measureWithSpacing(candidate) <= maxWidth) {
        current = candidate;
      } else {
        allLines.push(current);
        current = words[i];
      }
    }
    allLines.push(current);
  }
  return allLines;
}

function drawTextWithLetterSpacing(
  ctx: CanvasRenderingContext2D,
  text: string,
  x: number,
  y: number,
  align: 'left' | 'center' | 'right',
  letterSpacingPx: number,
  strokeWidth: number
) {
  if (Math.abs(letterSpacingPx) < 0.05) {
    ctx.textAlign = align;
    if (strokeWidth > 0) ctx.strokeText(text, x, y);
    ctx.fillText(text, x, y);
    return;
  }

  const chars = Array.from(text);
  const widths = chars.map((ch) => ctx.measureText(ch).width);
  const totalWidth =
    widths.reduce((acc, w) => acc + w, 0) + Math.max(0, chars.length - 1) * letterSpacingPx;

  let startX = x;
  if (align === 'center') startX = x - totalWidth / 2;
  else if (align === 'right') startX = x - totalWidth;

  ctx.textAlign = 'left';
  let cursor = startX;
  for (let i = 0; i < chars.length; i++) {
    if (strokeWidth > 0) ctx.strokeText(chars[i], cursor, y);
    ctx.fillText(chars[i], cursor, y);
    cursor += widths[i] + letterSpacingPx;
  }
}

async function renderImageLayer(ctx: CanvasRenderingContext2D, layer: ImageLayer) {
  let img: HTMLImageElement;
  try {
    img = await loadImage(layer.src);
  } catch {
    ctx.fillStyle = '#1f232c';
    ctx.fillRect(0, 0, layer.width, layer.height);
    return;
  }

  ctx.save();
  if (layer.borderRadius > 0) {
    drawRoundedRectPath(ctx, 0, 0, layer.width, layer.height, layer.borderRadius);
    ctx.clip();
  } else {
    ctx.beginPath();
    ctx.rect(0, 0, layer.width, layer.height);
    ctx.clip();
  }

  if (layer.flipX || layer.flipY) {
    ctx.translate(layer.flipX ? layer.width : 0, layer.flipY ? layer.height : 0);
    ctx.scale(layer.flipX ? -1 : 1, layer.flipY ? -1 : 1);
  }

  const filterStr = buildCssFilterString(layer.filters);
  if (filterStr !== 'none') {
    ctx.filter = filterStr;
  }

  const imgRatio = img.naturalWidth / Math.max(1, img.naturalHeight);
  const boxRatio = layer.width / Math.max(1, layer.height);
  let drawW = layer.width;
  let drawH = layer.height;
  let drawX = 0;
  let drawY = 0;

  if (layer.objectFit === 'cover') {
    if (imgRatio > boxRatio) {
      drawH = layer.height;
      drawW = drawH * imgRatio;
      drawX = (layer.width - drawW) / 2;
    } else {
      drawW = layer.width;
      drawH = drawW / imgRatio;
      drawY = (layer.height - drawH) / 2;
    }
  } else {
    if (imgRatio > boxRatio) {
      drawW = layer.width;
      drawH = drawW / imgRatio;
      drawY = (layer.height - drawH) / 2;
    } else {
      drawH = layer.height;
      drawW = drawH * imgRatio;
      drawX = (layer.width - drawW) / 2;
    }
  }

  ctx.imageSmoothingEnabled = true;
  ctx.imageSmoothingQuality = 'high';
  ctx.drawImage(img, drawX, drawY, drawW, drawH);
  ctx.filter = 'none';

  if (layer.overlayOpacity > 0) {
    ctx.fillStyle = layer.overlayColor;
    ctx.globalAlpha = layer.overlayOpacity;
    ctx.fillRect(0, 0, layer.width, layer.height);
  }
  ctx.restore();

  if (layer.strokeWidth > 0) {
    ctx.save();
    ctx.strokeStyle = layer.strokeColor;
    ctx.lineWidth = layer.strokeWidth;
    if (layer.borderRadius > 0) {
      drawRoundedRectPath(
        ctx,
        layer.strokeWidth / 2,
        layer.strokeWidth / 2,
        layer.width - layer.strokeWidth,
        layer.height - layer.strokeWidth,
        layer.borderRadius
      );
      ctx.stroke();
    } else {
      ctx.strokeRect(
        layer.strokeWidth / 2,
        layer.strokeWidth / 2,
        layer.width - layer.strokeWidth,
        layer.height - layer.strokeWidth
      );
    }
    ctx.restore();
  }
}

async function renderShapeLayer(ctx: CanvasRenderingContext2D, layer: ShapeLayer) {
  const svg = buildShapeSvgMarkup({
    kind: layer.shapeKind,
    width: layer.width,
    height: layer.height,
    fill: layer.fill,
    useGradient: layer.useGradient,
    gradientColor2: layer.gradientColor2,
    gradientAngle: layer.gradientAngle,
    strokeColor: layer.strokeColor,
    strokeWidth: layer.strokeWidth,
    strokeDashed: layer.strokeDashed,
    borderRadius: layer.borderRadius,
    uid: layer.id,
  });
  const url = `data:image/svg+xml;charset=utf-8,${encodeURIComponent(svg)}`;
  const img = await loadImage(url);
  ctx.drawImage(img, 0, 0, layer.width, layer.height);
}

async function renderStickerLayer(ctx: CanvasRenderingContext2D, layer: StickerLayer) {
  const svg = buildStickerSvgMarkup({
    kind: layer.stickerKind,
    color: layer.color,
    secondaryColor: layer.secondaryColor,
    strokeWidth: layer.strokeWidth,
  });
  const url = `data:image/svg+xml;charset=utf-8,${encodeURIComponent(svg)}`;
  const img = await loadImage(url);
  ctx.drawImage(img, 0, 0, layer.width, layer.height);
}

function renderTextLayer(ctx: CanvasRenderingContext2D, layer: TextLayer) {
  const pad = layer.backgroundColor !== 'transparent' ? layer.backgroundPadding : 0;

  if (layer.backgroundColor !== 'transparent') {
    ctx.save();
    ctx.fillStyle = layer.backgroundColor;
    if (layer.backgroundRadius > 0) {
      drawRoundedRectPath(ctx, 0, 0, layer.width, layer.height, layer.backgroundRadius);
      ctx.fill();
    } else {
      ctx.fillRect(0, 0, layer.width, layer.height);
    }
    ctx.restore();
  }

  let content = layer.text;
  if (layer.textTransform === 'uppercase') content = content.toUpperCase();
  else if (layer.textTransform === 'lowercase') content = content.toLowerCase();

  ctx.font = `${layer.fontStyle} ${layer.fontWeight} ${layer.fontSize}px "${layer.fontFamily}", sans-serif`;
  ctx.textBaseline = 'top';

  const letterSpacingPx = layer.letterSpacing * layer.fontSize;
  const maxTextWidth = Math.max(10, layer.width - pad * 2);
  const lines = wrapTextLines(ctx, content, maxTextWidth, letterSpacingPx);
  const lineAdvance = layer.fontSize * layer.lineHeight;

  if (layer.useGradient) {
    ctx.fillStyle = createLinearGradientForAngle(
      ctx,
      0,
      0,
      layer.width,
      Math.max(layer.height, lines.length * lineAdvance),
      layer.gradientAngle,
      layer.color,
      layer.gradientColor2
    );
  } else {
    ctx.fillStyle = layer.color;
  }

  if (layer.strokeWidth > 0) {
    ctx.strokeStyle = layer.strokeColor;
    ctx.lineWidth = layer.strokeWidth;
    ctx.lineJoin = 'round';
  }

  const anchorX =
    layer.textAlign === 'center'
      ? layer.width / 2
      : layer.textAlign === 'right'
        ? layer.width - pad
        : pad;

  const startY = pad + (lineAdvance - layer.fontSize) * 0.35;

  for (let i = 0; i < lines.length; i++) {
    drawTextWithLetterSpacing(
      ctx,
      lines[i],
      anchorX,
      startY + i * lineAdvance,
      layer.textAlign,
      letterSpacingPx,
      layer.strokeWidth
    );
  }
}

function renderTextureOverlay(
  ctx: CanvasRenderingContext2D,
  width: number,
  height: number,
  doc: PosterDocument
) {
  const { texture, textureIntensity, vignette } = doc.background;

  if (texture !== 'none' && textureIntensity > 0) {
    ctx.save();
    const alpha = (textureIntensity / 100) * 0.45;

    if (texture === 'film-grain' || texture === 'paper-fiber') {
      const tileSize = 180;
      const tile = document.createElement('canvas');
      tile.width = tileSize;
      tile.height = tileSize;
      const tctx = tile.getContext('2d');
      if (tctx) {
        const imgData = tctx.createImageData(tileSize, tileSize);
        const data = imgData.data;
        let seed = 1337;
        for (let i = 0; i < data.length; i += 4) {
          seed = (seed * 16807) % 2147483647;
          const v = (seed % 255);
          data[i] = texture === 'paper-fiber' ? Math.min(255, v + 12) : v;
          data[i + 1] = v;
          data[i + 2] = texture === 'paper-fiber' ? Math.max(0, v - 10) : v;
          data[i + 3] = Math.round(alpha * 180);
        }
        tctx.putImageData(imgData, 0, 0);
        const pat = ctx.createPattern(tile, 'repeat');
        if (pat) {
          ctx.globalCompositeOperation = 'overlay';
          ctx.fillStyle = pat;
          ctx.fillRect(0, 0, width, height);
        }
      }
    } else if (texture === 'halftone') {
      const spacing = 14;
      const radius = 1.7;
      ctx.fillStyle = `rgba(255, 255, 255, ${alpha * 0.65})`;
      for (let y = spacing / 2; y < height; y += spacing) {
        for (let x = spacing / 2; x < width; x += spacing) {
          ctx.beginPath();
          ctx.arc(x, y, radius, 0, Math.PI * 2);
          ctx.fill();
        }
      }
    } else if (texture === 'swiss-grid') {
      const step = 90;
      ctx.strokeStyle = `rgba(255, 255, 255, ${alpha * 0.55})`;
      ctx.lineWidth = 1;
      for (let x = step; x < width; x += step) {
        ctx.beginPath();
        ctx.moveTo(x, 0);
        ctx.lineTo(x, height);
        ctx.stroke();
      }
      for (let y = step; y < height; y += step) {
        ctx.beginPath();
        ctx.moveTo(0, y);
        ctx.lineTo(width, y);
        ctx.stroke();
      }
    }
    ctx.restore();
  }

  if (vignette > 0) {
    ctx.save();
    const cx = width / 2;
    const cy = height / 2;
    const rInner = Math.min(width, height) * 0.28;
    const rOuter = Math.sqrt(cx * cx + cy * cy);
    const grad = ctx.createRadialGradient(cx, cy, rInner, cx, cy, rOuter);
    grad.addColorStop(0, 'rgba(0,0,0,0)');
    grad.addColorStop(1, `rgba(0,0,0,${((vignette / 100) * 0.85).toFixed(3)})`);
    ctx.fillStyle = grad;
    ctx.fillRect(0, 0, width, height);
    ctx.restore();
  }
}

function drawCropMarks(
  ctx: CanvasRenderingContext2D,
  bleed: number,
  artW: number,
  artH: number
) {
  ctx.save();
  ctx.strokeStyle = '#18181B';
  ctx.lineWidth = 1.5;
  const markLen = Math.max(14, bleed * 0.6);
  const gap = 6;

  const corners = [
    { x: bleed, y: bleed, dx: -1, dy: -1 },
    { x: bleed + artW, y: bleed, dx: 1, dy: -1 },
    { x: bleed, y: bleed + artH, dx: -1, dy: 1 },
    { x: bleed + artW, y: bleed + artH, dx: 1, dy: 1 },
  ];

  for (const c of corners) {
    ctx.beginPath();
    ctx.moveTo(c.x + c.dx * gap, c.y);
    ctx.lineTo(c.x + c.dx * (gap + markLen), c.y);
    ctx.moveTo(c.x, c.y + c.dy * gap);
    ctx.lineTo(c.x, c.y + c.dy * (gap + markLen));
    ctx.stroke();
  }
  ctx.restore();
}

export async function renderPosterToCanvas(
  doc: PosterDocument,
  settings: ExportSettings
): Promise<HTMLCanvasElement> {
  if (document.fonts && document.fonts.ready) {
    await document.fonts.ready;
  }

  const bleed = settings.includeCropMarks ? settings.bleedPx : 0;
  const totalBaseW = doc.width + bleed * 2;
  const totalBaseH = doc.height + bleed * 2;

  const canvas = document.createElement('canvas');
  canvas.width = Math.round(totalBaseW * settings.scale);
  canvas.height = Math.round(totalBaseH * settings.scale);

  const ctx = canvas.getContext('2d');
  if (!ctx) throw new Error('Unable to initialize 2D rendering context.');

  ctx.scale(settings.scale, settings.scale);

  if (settings.includeCropMarks) {
    ctx.fillStyle = '#FFFFFF';
    ctx.fillRect(0, 0, totalBaseW, totalBaseH);
  }

  ctx.save();
  ctx.translate(bleed, bleed);

  // Clip to artboard
  ctx.beginPath();
  ctx.rect(0, 0, doc.width, doc.height);
  ctx.clip();

  // Background fill
  if (!settings.transparentBackground || settings.format === 'jpeg') {
    if (doc.background.type === 'solid') {
      ctx.fillStyle = doc.background.color1;
      ctx.fillRect(0, 0, doc.width, doc.height);
    } else if (doc.background.type === 'linear-gradient') {
      ctx.fillStyle = createLinearGradientForAngle(
        ctx,
        0,
        0,
        doc.width,
        doc.height,
        doc.background.gradientAngle,
        doc.background.color1,
        doc.background.color2
      );
      ctx.fillRect(0, 0, doc.width, doc.height);
    } else {
      const cx = doc.width / 2;
      const cy = doc.height / 2;
      const r = Math.max(doc.width, doc.height) * 0.72;
      const grad = ctx.createRadialGradient(cx, cy, 0, cx, cy, r);
      grad.addColorStop(0, doc.background.color1);
      grad.addColorStop(1, doc.background.color2);
      ctx.fillStyle = grad;
      ctx.fillRect(0, 0, doc.width, doc.height);
    }
  }

  // Layers
  for (const layer of doc.layers) {
    if (!layer.visible) continue;
    ctx.save();
    ctx.globalAlpha = layer.opacity;
    ctx.globalCompositeOperation = mapBlendMode(layer.blendMode);

    const cx = layer.x + layer.width / 2;
    const cy = layer.y + layer.height / 2;
    ctx.translate(cx, cy);
    if (layer.rotation !== 0) {
      ctx.rotate((layer.rotation * Math.PI) / 180);
    }
    ctx.translate(-layer.width / 2, -layer.height / 2);

    if (layer.shadow.enabled) {
      ctx.shadowColor = layer.shadow.color;
      ctx.shadowBlur = layer.shadow.blur;
      ctx.shadowOffsetX = layer.shadow.offsetX;
      ctx.shadowOffsetY = layer.shadow.offsetY;
    }

    if (layer.type === 'image') {
      await renderImageLayer(ctx, layer);
    } else if (layer.type === 'shape') {
      await renderShapeLayer(ctx, layer);
    } else if (layer.type === 'sticker') {
      await renderStickerLayer(ctx, layer);
    } else if (layer.type === 'text') {
      renderTextLayer(ctx, layer);
    }

    ctx.restore();
  }

  // Atmospheric texture + vignette
  renderTextureOverlay(ctx, doc.width, doc.height, doc);
  ctx.restore();

  if (settings.includeCropMarks) {
    drawCropMarks(ctx, bleed, doc.width, doc.height);
  }

  return canvas;
}

export async function exportPosterToSvgString(doc: PosterDocument): Promise<string> {
  const escapeXml = (s: string) =>
    s
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');

  const parts: string[] = [];
  if (doc.background.type === 'solid') {
    parts.push(`<rect width="${doc.width}" height="${doc.height}" fill="${doc.background.color1}" />`);
  } else {
    parts.push(
      `<defs><linearGradient id="bgGrad" x1="0%" y1="0%" x2="100%" y2="100%"><stop offset="0%" stop-color="${doc.background.color1}" /><stop offset="100%" stop-color="${doc.background.color2}" /></linearGradient></defs><rect width="${doc.width}" height="${doc.height}" fill="url(#bgGrad)" />`
    );
  }

  for (const layer of doc.layers) {
    if (!layer.visible) continue;
    const cx = layer.x + layer.width / 2;
    const cy = layer.y + layer.height / 2;
    const transform =
      layer.rotation !== 0 ? ` transform="rotate(${layer.rotation} ${cx} ${cy})"` : '';

    if (layer.type === 'image') {
      const absUrl = layer.src.startsWith('data:')
        ? layer.src
        : new URL(layer.src, window.location.origin).href;
      parts.push(
        `<image href="${escapeXml(absUrl)}" x="${layer.x}" y="${layer.y}" width="${layer.width}" height="${layer.height}" preserveAspectRatio="${layer.objectFit === 'cover' ? 'xMidYMid slice' : 'xMidYMid meet'}" opacity="${layer.opacity}"${transform} />`
      );
    } else if (layer.type === 'shape') {
      const innerSvg = buildShapeSvgMarkup({
        kind: layer.shapeKind,
        width: layer.width,
        height: layer.height,
        fill: layer.fill,
        useGradient: layer.useGradient,
        gradientColor2: layer.gradientColor2,
        gradientAngle: layer.gradientAngle,
        strokeColor: layer.strokeColor,
        strokeWidth: layer.strokeWidth,
        strokeDashed: layer.strokeDashed,
        borderRadius: layer.borderRadius,
        uid: layer.id,
      });
      parts.push(
        `<g opacity="${layer.opacity}" transform="translate(${layer.x} ${layer.y})${layer.rotation ? ` rotate(${layer.rotation} ${layer.width / 2} ${layer.height / 2})` : ''}">${innerSvg}</g>`
      );
    } else if (layer.type === 'sticker') {
      const innerSvg = buildStickerSvgMarkup({
        kind: layer.stickerKind,
        color: layer.color,
        secondaryColor: layer.secondaryColor,
        strokeWidth: layer.strokeWidth,
      });
      parts.push(
        `<g opacity="${layer.opacity}" transform="translate(${layer.x} ${layer.y})${layer.rotation ? ` rotate(${layer.rotation} ${layer.width / 2} ${layer.height / 2})` : ''}"><svg width="${layer.width}" height="${layer.height}" viewBox="0 0 100 100">${innerSvg.replace(/^<svg[^>]*>|<\/svg>$/g, '')}</svg></g>`
      );
    } else if (layer.type === 'text') {
      const content =
        layer.textTransform === 'uppercase'
          ? layer.text.toUpperCase()
          : layer.textTransform === 'lowercase'
            ? layer.text.toLowerCase()
            : layer.text;
      const lines = content.split('\n');
      const anchor =
        layer.textAlign === 'center' ? 'middle' : layer.textAlign === 'right' ? 'end' : 'start';
      const tx =
        layer.textAlign === 'center'
          ? layer.x + layer.width / 2
          : layer.textAlign === 'right'
            ? layer.x + layer.width
            : layer.x;
      const tspans = lines
        .map(
          (line, idx) =>
            `<tspan x="${tx}" dy="${idx === 0 ? 0 : layer.fontSize * layer.lineHeight}">${escapeXml(line)}</tspan>`
        )
        .join('');
      parts.push(
        `<text x="${tx}" y="${layer.y + layer.fontSize * 0.9}" text-anchor="${anchor}" font-family="${escapeXml(layer.fontFamily)}, sans-serif" font-size="${layer.fontSize}" font-weight="${layer.fontWeight}" font-style="${layer.fontStyle}" letter-spacing="${layer.letterSpacing}em" fill="${layer.color}" opacity="${layer.opacity}"${transform}>${tspans}</text>`
      );
    }
  }

  return `<?xml version="1.0" encoding="UTF-8"?>\n<svg xmlns="http://www.w3.org/2000/svg" width="${doc.width}" height="${doc.height}" viewBox="0 0 ${doc.width} ${doc.height}">${parts.join('\n')}</svg>`;
}

export async function triggerPosterDownload(
  doc: PosterDocument,
  settings: ExportSettings
): Promise<{ filename: string; pixelWidth: number; pixelHeight: number }> {
  const safeName = (doc.title || 'forma-poster')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-|-$/g, '');

  if (settings.format === 'svg') {
    const svgString = await exportPosterToSvgString(doc);
    const filename = `${safeName || 'poster'}.svg`;

    if (Capacitor.isNativePlatform()) {
      const saved = await Filesystem.writeFile({
        path: filename,
        data: svgString,
        directory: Directory.Cache,
        encoding: Encoding.UTF8,
      });
      await Share.share({
        title: doc.title || 'Forma Studio Poster',
        url: saved.uri,
        dialogTitle: 'Save or share poster',
      });
      return { filename, pixelWidth: doc.width, pixelHeight: doc.height };
    }

    const blob = new Blob([svgString], { type: 'image/svg+xml;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    URL.revokeObjectURL(url);
    return { filename, pixelWidth: doc.width, pixelHeight: doc.height };
  }

  const canvas = await renderPosterToCanvas(doc, settings);
  const mimeMap = {
    png: 'image/png',
    jpeg: 'image/jpeg',
    webp: 'image/webp',
  } as const;
  const extMap = {
    png: 'png',
    jpeg: 'jpg',
    webp: 'webp',
  } as const;

  const mime = mimeMap[settings.format];
  const ext = extMap[settings.format];
  const dataUrl = canvas.toDataURL(mime, settings.format === 'png' ? undefined : settings.quality);
  const filename = `${safeName || 'poster'}-${canvas.width}x${canvas.height}.${ext}`;

  if (Capacitor.isNativePlatform()) {
    const base64Data = dataUrl.split(',')[1] ?? '';
    const saved = await Filesystem.writeFile({
      path: filename,
      data: base64Data,
      directory: Directory.Cache,
    });
    await Share.share({
      title: doc.title || 'Forma Studio Poster',
      url: saved.uri,
      dialogTitle: 'Save or share high-res poster',
    });
    return { filename, pixelWidth: canvas.width, pixelHeight: canvas.height };
  }

  const a = document.createElement('a');
  a.href = dataUrl;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);

  return { filename, pixelWidth: canvas.width, pixelHeight: canvas.height };
}
