import * as THREE from 'three';
import { TrackTheme } from './types';

export interface ThemePalette {
  bg: number;
  fog: number;
  horizonGlow: number;
  deckBase: string;
  deckLine: string;
  deckAccent: string;
  railEmissive: number;
  keyLight: number;
  hemiSky: number;
  hemiGround: number;
  rimLight: number;
  monolithColor: number;
  monolithEmissive: number;
}

export const THEME_PALETTES: Record<TrackTheme, ThemePalette> = {
  obsidian: {
    bg: 0x060b14,
    fog: 0x060b14,
    horizonGlow: 0x0e2a47,
    deckBase: '#0d1726',
    deckLine: '#1e3a5f',
    deckAccent: '#22d3ee',
    railEmissive: 0x16a3c7,
    keyLight: 0xfff3e0,
    hemiSky: 0x3b82f6,
    hemiGround: 0x0b1220,
    rimLight: 0x22d3ee,
    monolithColor: 0x111d30,
    monolithEmissive: 0x0a253d,
  },
  solar: {
    bg: 0x120a0d,
    fog: 0x120a0d,
    horizonGlow: 0x451a17,
    deckBase: '#1b141a',
    deckLine: '#4a2e33',
    deckAccent: '#f59e0b',
    railEmissive: 0xd97706,
    keyLight: 0xffdfba,
    hemiSky: 0xfb923c,
    hemiGround: 0x1c1016,
    rimLight: 0xf59e0b,
    monolithColor: 0x24171c,
    monolithEmissive: 0x3d1e14,
  },
  cryo: {
    bg: 0x050e17,
    fog: 0x050e17,
    horizonGlow: 0x13384c,
    deckBase: '#0c1c29',
    deckLine: '#23506b',
    deckAccent: '#5eead4',
    railEmissive: 0x2dd4bf,
    keyLight: 0xe6f7ff,
    hemiSky: 0x67e8f9,
    hemiGround: 0x091520,
    rimLight: 0x34d399,
    monolithColor: 0x112536,
    monolithEmissive: 0x0f3b4a,
  },
};

export function createRoadTextures(
  lanes: 5 | 7,
  palette: ThemePalette,
  maxAnisotropy: number
): { map: THREE.CanvasTexture; roughnessMap: THREE.CanvasTexture } {
  const width = 512;
  const height = 512;

  const albedoCanvas = document.createElement('canvas');
  albedoCanvas.width = width;
  albedoCanvas.height = height;
  const ctx = albedoCanvas.getContext('2d')!;

  ctx.fillStyle = palette.deckBase;
  ctx.fillRect(0, 0, width, height);

  // Subtle composite carbon/asphalt micro-grain
  for (let i = 0; i < 4200; i++) {
    const x = (i * 73) % width;
    const y = (i * 197) % height;
    const v = i % 3 === 0 ? 255 : 0;
    ctx.fillStyle = `rgba(${v},${v},${v},0.028)`;
    ctx.fillRect(x, y, 2, 2);
  }

  // Horizontal precision speed-tick grid lines
  ctx.strokeStyle = 'rgba(148, 163, 184, 0.08)';
  ctx.lineWidth = 2;
  for (let y = 0; y < height; y += 64) {
    ctx.beginPath();
    ctx.moveTo(0, y);
    ctx.lineTo(width, y);
    ctx.stroke();
  }

  // Subtle brushed lane channels
  const laneWidth = width / lanes;
  for (let i = 0; i < lanes; i++) {
    if (i % 2 === 1) {
      ctx.fillStyle = 'rgba(255,255,255,0.02)';
      ctx.fillRect(i * laneWidth + 3, 0, laneWidth - 6, height);
    }
    // Center faint chevron tick in every lane for forward speed cue
    const cx = i * laneWidth + laneWidth * 0.5;
    ctx.strokeStyle = 'rgba(148, 163, 184, 0.14)';
    ctx.lineWidth = 2;
    ctx.beginPath();
    ctx.moveTo(cx - 12, height * 0.52);
    ctx.lineTo(cx, height * 0.45);
    ctx.lineTo(cx + 12, height * 0.52);
    ctx.stroke();
  }

  // Dashed lane divider lines
  ctx.strokeStyle = palette.deckLine;
  ctx.lineWidth = 4;
  ctx.setLineDash([44, 44]);
  for (let i = 1; i < lanes; i++) {
    const x = i * laneWidth;
    ctx.beginPath();
    ctx.moveTo(x, 0);
    ctx.lineTo(x, height);
    ctx.stroke();
  }
  ctx.setLineDash([]);

  // Edge shoulder lines
  ctx.fillStyle = palette.deckAccent;
  ctx.fillRect(0, 0, 8, height);
  ctx.fillRect(width - 8, 0, 8, height);

  const map = new THREE.CanvasTexture(albedoCanvas);
  map.colorSpace = THREE.SRGBColorSpace;
  map.wrapS = THREE.ClampToEdgeWrapping;
  map.wrapT = THREE.RepeatWrapping;
  map.repeat.set(1, 12);
  map.anisotropy = Math.min(8, maxAnisotropy);

  // Roughness map (linear space)
  const roughCanvas = document.createElement('canvas');
  roughCanvas.width = 256;
  roughCanvas.height = 256;
  const rctx = roughCanvas.getContext('2d')!;
  rctx.fillStyle = '#a8a8a8';
  rctx.fillRect(0, 0, 256, 256);
  for (let i = 0; i < 1600; i++) {
    const x = (i * 53) % 256;
    const y = (i * 119) % 256;
    const shade = 135 + ((i * 29) % 70);
    rctx.fillStyle = `rgb(${shade},${shade},${shade})`;
    rctx.fillRect(x, y, 3, 6);
  }
  const roughnessMap = new THREE.CanvasTexture(roughCanvas);
  roughnessMap.wrapS = THREE.ClampToEdgeWrapping;
  roughnessMap.wrapT = THREE.RepeatWrapping;
  roughnessMap.repeat.set(1, 12);

  return { map, roughnessMap };
}

export function createContactShadowTexture(): THREE.CanvasTexture {
  const size = 128;
  const canvas = document.createElement('canvas');
  canvas.width = size;
  canvas.height = size;
  const ctx = canvas.getContext('2d')!;
  const grad = ctx.createRadialGradient(
    size / 2,
    size / 2,
    size * 0.08,
    size / 2,
    size / 2,
    size * 0.48
  );
  grad.addColorStop(0, 'rgba(0, 0, 0, 0.72)');
  grad.addColorStop(0.55, 'rgba(0, 0, 0, 0.34)');
  grad.addColorStop(1, 'rgba(0, 0, 0, 0)');
  ctx.fillStyle = grad;
  ctx.fillRect(0, 0, size, size);
  const tex = new THREE.CanvasTexture(canvas);
  tex.colorSpace = THREE.SRGBColorSpace;
  return tex;
}

export function createHazardStripeTexture(): THREE.CanvasTexture {
  const size = 128;
  const canvas = document.createElement('canvas');
  canvas.width = size;
  canvas.height = size;
  const ctx = canvas.getContext('2d')!;
  ctx.fillStyle = '#3b0a14';
  ctx.fillRect(0, 0, size, size);
  ctx.fillStyle = '#f43f5e';
  for (let i = -size; i < size * 2; i += 32) {
    ctx.beginPath();
    ctx.moveTo(i, 0);
    ctx.lineTo(i + 16, 0);
    ctx.lineTo(i + 16 - size, size);
    ctx.lineTo(i - size, size);
    ctx.closePath();
    ctx.fill();
  }
  const tex = new THREE.CanvasTexture(canvas);
  tex.colorSpace = THREE.SRGBColorSpace;
  tex.wrapS = THREE.RepeatWrapping;
  tex.wrapT = THREE.RepeatWrapping;
  return tex;
}
