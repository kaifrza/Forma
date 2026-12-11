import type { ShapeKind, StickerKind } from '../types/poster';

export function buildShapeSvgMarkup(opts: {
  kind: ShapeKind;
  width: number;
  height: number;
  fill: string;
  useGradient: boolean;
  gradientColor2: string;
  gradientAngle: number;
  strokeColor: string;
  strokeWidth: number;
  strokeDashed: boolean;
  borderRadius: number;
  uid: string;
}): string {
  const {
    kind,
    width,
    height,
    fill,
    useGradient,
    gradientColor2,
    gradientAngle,
    strokeColor,
    strokeWidth,
    strokeDashed,
    borderRadius,
    uid,
  } = opts;

  const w = Math.max(1, width);
  const h = Math.max(1, height);
  const sw = Math.max(0, strokeWidth);
  const pad = sw / 2;
  const dashAttr = strokeDashed ? `stroke-dasharray="${Math.max(6, sw * 3)} ${Math.max(4, sw * 2)}"` : '';
  const rad = (gradientAngle * Math.PI) / 180;
  const x1 = 50 - Math.sin(rad) * 50;
  const y1 = 50 + Math.cos(rad) * 50;
  const x2 = 50 + Math.sin(rad) * 50;
  const y2 = 50 - Math.cos(rad) * 50;

  const gradId = `sg_${uid}`;
  const fillVal =
    fill === 'transparent'
      ? 'none'
      : useGradient
        ? `url(#${gradId})`
        : fill;
  const strokeVal = sw > 0 ? strokeColor : 'none';

  const defs = useGradient
    ? `<defs><linearGradient id="${gradId}" x1="${x1.toFixed(1)}%" y1="${y1.toFixed(1)}%" x2="${x2.toFixed(1)}%" y2="${y2.toFixed(1)}%"><stop offset="0%" stop-color="${fill}" /><stop offset="100%" stop-color="${gradientColor2}" /></linearGradient></defs>`
    : '';

  let geom = '';
  switch (kind) {
    case 'rectangle': {
      const r = Math.min(borderRadius, w / 2, h / 2);
      geom = `<rect x="${pad}" y="${pad}" width="${Math.max(1, w - sw)}" height="${Math.max(1, h - sw)}" rx="${r}" ry="${r}" fill="${fillVal}" stroke="${strokeVal}" stroke-width="${sw}" ${dashAttr} />`;
      break;
    }
    case 'pill': {
      const r = Math.min(w, h) / 2;
      geom = `<rect x="${pad}" y="${pad}" width="${Math.max(1, w - sw)}" height="${Math.max(1, h - sw)}" rx="${r}" ry="${r}" fill="${fillVal}" stroke="${strokeVal}" stroke-width="${sw}" ${dashAttr} />`;
      break;
    }
    case 'circle': {
      geom = `<ellipse cx="${w / 2}" cy="${h / 2}" rx="${Math.max(1, w / 2 - pad)}" ry="${Math.max(1, h / 2 - pad)}" fill="${fillVal}" stroke="${strokeVal}" stroke-width="${sw}" ${dashAttr} />`;
      break;
    }
    case 'frame': {
      const frameSw = Math.max(2, sw || 3);
      const fp = frameSw / 2;
      const r = Math.min(borderRadius, w / 2, h / 2);
      geom = `<rect x="${fp}" y="${fp}" width="${Math.max(1, w - frameSw)}" height="${Math.max(1, h - frameSw)}" rx="${r}" ry="${r}" fill="${fill === 'transparent' ? 'none' : fillVal}" stroke="${strokeColor}" stroke-width="${frameSw}" ${dashAttr} />`;
      break;
    }
    case 'line': {
      const lineW = Math.max(2, sw || h);
      geom = `<line x1="0" y1="${h / 2}" x2="${w}" y2="${h / 2}" stroke="${strokeColor || fill}" stroke-width="${lineW}" ${dashAttr} stroke-linecap="round" />`;
      break;
    }
    case 'triangle': {
      const pts = `${w / 2},${pad} ${w - pad},${h - pad} ${pad},${h - pad}`;
      geom = `<polygon points="${pts}" fill="${fillVal}" stroke="${strokeVal}" stroke-width="${sw}" stroke-linejoin="round" ${dashAttr} />`;
      break;
    }
    case 'diamond': {
      const pts = `${w / 2},${pad} ${w - pad},${h / 2} ${w / 2},${h - pad} ${pad},${h / 2}`;
      geom = `<polygon points="${pts}" fill="${fillVal}" stroke="${strokeVal}" stroke-width="${sw}" stroke-linejoin="round" ${dashAttr} />`;
      break;
    }
    case 'hexagon': {
      const rx = w / 2 - pad;
      const ry = h / 2 - pad;
      const cx = w / 2;
      const cy = h / 2;
      const pts = Array.from({ length: 6 }, (_, i) => {
        const angle = (Math.PI / 3) * i - Math.PI / 2;
        return `${(cx + rx * Math.cos(angle)).toFixed(1)},${(cy + ry * Math.sin(angle)).toFixed(1)}`;
      }).join(' ');
      geom = `<polygon points="${pts}" fill="${fillVal}" stroke="${strokeVal}" stroke-width="${sw}" stroke-linejoin="round" ${dashAttr} />`;
      break;
    }
    case 'star': {
      const cx = w / 2;
      const cy = h / 2;
      const outerX = w / 2 - pad;
      const outerY = h / 2 - pad;
      const innerX = outerX * 0.42;
      const innerY = outerY * 0.42;
      const pts = Array.from({ length: 10 }, (_, i) => {
        const angle = (Math.PI / 5) * i - Math.PI / 2;
        const rx = i % 2 === 0 ? outerX : innerX;
        const ry = i % 2 === 0 ? outerY : innerY;
        return `${(cx + rx * Math.cos(angle)).toFixed(1)},${(cy + ry * Math.sin(angle)).toFixed(1)}`;
      }).join(' ');
      geom = `<polygon points="${pts}" fill="${fillVal}" stroke="${strokeVal}" stroke-width="${sw}" stroke-linejoin="round" ${dashAttr} />`;
      break;
    }
    case 'arch': {
      const r = Math.min(w / 2 - pad, h - pad * 2);
      const d = `M ${pad},${h - pad} L ${pad},${pad + r} A ${r},${r} 0 0 1 ${w - pad},${pad + r} L ${w - pad},${h - pad} Z`;
      geom = `<path d="${d}" fill="${fillVal}" stroke="${strokeVal}" stroke-width="${sw}" ${dashAttr} />`;
      break;
    }
  }

  return `<svg xmlns="http://www.w3.org/2000/svg" width="${w}" height="${h}" viewBox="0 0 ${w} ${h}" preserveAspectRatio="none" style="width:100%;height:100%;display:block">${defs}${geom}</svg>`;
}

export function buildStickerSvgMarkup(opts: {
  kind: StickerKind;
  color: string;
  secondaryColor: string;
  strokeWidth?: number;
}): string {
  const { kind, color, secondaryColor, strokeWidth = 2.5 } = opts;

  let inner = '';
  switch (kind) {
    case 'starburst': {
      const spikes = 20;
      const pts: string[] = [];
      for (let i = 0; i < spikes * 2; i++) {
        const r = i % 2 === 0 ? 48 : 39;
        const a = (Math.PI * i) / spikes;
        pts.push(`${(50 + r * Math.cos(a)).toFixed(2)},${(50 + r * Math.sin(a)).toFixed(2)}`);
      }
      inner = `<polygon points="${pts.join(' ')}" fill="${color}" /><circle cx="50" cy="50" r="32" fill="none" stroke="${secondaryColor}" stroke-width="1.5" stroke-dasharray="3 3" opacity="0.65" />`;
      break;
    }
    case 'swiss-cross': {
      inner = `<rect x="34" y="8" width="32" height="84" fill="${color}" /><rect x="8" y="34" width="84" height="32" fill="${color}" />`;
      break;
    }
    case 'barcode': {
      const bars = [
        [4, 4], [11, 2], [16, 6], [25, 2], [30, 3], [36, 5], [44, 2],
        [49, 7], [59, 2], [64, 4], [71, 2], [76, 6], [85, 3], [91, 5],
      ];
      const rects = bars
        .map(([x, w]) => `<rect x="${x}" y="10" width="${w}" height="68" fill="${color}" />`)
        .join('');
      inner = `${rects}<text x="50" y="92" text-anchor="middle" font-family="monospace" font-size="11" letter-spacing="3" fill="${secondaryColor}">0426 8901 2026</text>`;
      break;
    }
    case 'globe': {
      inner = `
        <circle cx="50" cy="50" r="42" fill="none" stroke="${color}" stroke-width="${strokeWidth}" />
        <ellipse cx="50" cy="50" rx="22" ry="42" fill="none" stroke="${color}" stroke-width="${strokeWidth * 0.8}" />
        <line x1="8" y1="50" x2="92" y2="50" stroke="${color}" stroke-width="${strokeWidth * 0.8}" />
        <line x1="50" y1="8" x2="50" y2="92" stroke="${color}" stroke-width="${strokeWidth * 0.8}" />
        <path d="M14 30 Q50 38 86 30" fill="none" stroke="${color}" stroke-width="${strokeWidth * 0.75}" />
        <path d="M14 70 Q50 62 86 70" fill="none" stroke="${color}" stroke-width="${strokeWidth * 0.75}" />
      `;
      break;
    }
    case 'arrow-editorial': {
      inner = `
        <line x1="12" y1="50" x2="84" y2="50" stroke="${color}" stroke-width="${strokeWidth * 2}" stroke-linecap="square" />
        <polyline points="56,22 86,50 56,78" fill="none" stroke="${color}" stroke-width="${strokeWidth * 2}" stroke-linecap="square" stroke-linejoin="miter" />
      `;
      break;
    }
    case 'spark': {
      inner = `<path d="M50 4 C52 34 66 48 96 50 C66 52 52 66 50 96 C48 66 34 52 4 50 C34 48 48 34 50 4 Z" fill="${color}" />`;
      break;
    }
    case 'stamp-ring': {
      inner = `
        <circle cx="50" cy="50" r="45" fill="none" stroke="${color}" stroke-width="3" />
        <circle cx="50" cy="50" r="36" fill="none" stroke="${color}" stroke-width="1.2" stroke-dasharray="4 3" />
        <circle cx="50" cy="50" r="16" fill="${color}" />
        <path d="M50 38 L53 47 L62 50 L53 53 L50 62 L47 53 L38 50 L47 47 Z" fill="${secondaryColor}" />
        <circle cx="50" cy="12" r="2.2" fill="${color}" />
        <circle cx="50" cy="88" r="2.2" fill="${color}" />
        <circle cx="12" cy="50" r="2.2" fill="${color}" />
        <circle cx="88" cy="50" r="2.2" fill="${color}" />
      `;
      break;
    }
    case 'vinyl': {
      inner = `
        <circle cx="50" cy="50" r="45" fill="none" stroke="${color}" stroke-width="2.5" />
        <circle cx="50" cy="50" r="36" fill="none" stroke="${color}" stroke-width="1.2" opacity="0.65" />
        <circle cx="50" cy="50" r="28" fill="none" stroke="${color}" stroke-width="1.2" opacity="0.55" />
        <circle cx="50" cy="50" r="18" fill="${color}" />
        <circle cx="50" cy="50" r="5" fill="${secondaryColor}" />
      `;
      break;
    }
    case 'laurel': {
      inner = `
        <path d="M44 84 C20 74 14 48 26 22" fill="none" stroke="${color}" stroke-width="2.5" stroke-linecap="round" />
        <path d="M56 84 C80 74 86 48 74 22" fill="none" stroke="${color}" stroke-width="2.5" stroke-linecap="round" />
        <ellipse cx="22" cy="64" rx="8" ry="4" transform="rotate(-30 22 64)" fill="${color}" />
        <ellipse cx="18" cy="48" rx="8" ry="4" transform="rotate(-12 18 48)" fill="${color}" />
        <ellipse cx="22" cy="32" rx="8" ry="4" transform="rotate(14 22 32)" fill="${color}" />
        <ellipse cx="78" cy="64" rx="8" ry="4" transform="rotate(30 78 64)" fill="${color}" />
        <ellipse cx="82" cy="48" rx="8" ry="4" transform="rotate(12 82 48)" fill="${color}" />
        <ellipse cx="78" cy="32" rx="8" ry="4" transform="rotate(-14 78 32)" fill="${color}" />
        <polygon points="50,18 53,27 62,27 55,32 58,41 50,36 42,41 45,32 38,27 47,27" fill="${secondaryColor}" />
      `;
      break;
    }
    case 'eye-motif': {
      inner = `
        <path d="M6 50 Q50 14 94 50 Q50 86 6 50 Z" fill="none" stroke="${color}" stroke-width="3.2" />
        <circle cx="50" cy="50" r="16" fill="${color}" />
        <circle cx="50" cy="50" r="7" fill="${secondaryColor}" />
      `;
      break;
    }
    case 'wave-lines': {
      inner = `
        <path d="M4 30 Q20 12 36 30 T68 30 T100 30" fill="none" stroke="${color}" stroke-width="${strokeWidth}" stroke-linecap="round" />
        <path d="M4 50 Q20 32 36 50 T68 50 T100 50" fill="none" stroke="${color}" stroke-width="${strokeWidth}" stroke-linecap="round" />
        <path d="M4 70 Q20 52 36 70 T68 70 T100 70" fill="none" stroke="${secondaryColor}" stroke-width="${strokeWidth}" stroke-linecap="round" />
      `;
      break;
    }
    case 'qr-grid': {
      const cells = [
        [10, 10, 24, 24], [66, 10, 24, 24], [10, 66, 24, 24],
        [44, 14, 12, 12], [44, 38, 12, 12], [14, 44, 12, 12],
        [66, 44, 12, 12], [78, 56, 12, 12], [44, 66, 12, 24],
        [66, 74, 24, 16],
      ];
      inner = cells
        .map(([x, y, w, h]) => `<rect x="${x}" y="${y}" width="${w}" height="${h}" fill="${color}" />`)
        .join('') +
        `<rect x="16" y="16" width="12" height="12" fill="${secondaryColor}" />
         <rect x="72" y="16" width="12" height="12" fill="${secondaryColor}" />
         <rect x="16" y="72" width="12" height="12" fill="${secondaryColor}" />`;
      break;
    }
  }

  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">${inner}</svg>`;
}
