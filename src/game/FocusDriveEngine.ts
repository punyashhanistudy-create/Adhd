import * as THREE from 'three';
import { RoomEnvironment } from 'three/addons/environments/RoomEnvironment.js';
import {
  applyScoreDelta,
  computeDifficultyParams,
  computeMean,
  computeOverallAccuracyPct,
  computeScoreDelta,
  createEmptyStats,
  evaluateAdaptiveDifficulty,
  getSessionPhase,
  pickDistractorRule,
  pickNextTargetRule,
  rollStimulusKind,
} from './adaptiveEngine';
import { buildSessionRecord } from './analytics';
import { focusAudio, triggerHaptic } from './audio';
import {
  buildNoGoStimulus,
  buildObstacleModel,
  buildPlayerVehicle,
  buildShapeStimulus,
  createSharedGeometries,
  PlayerRig,
  SharedGeometries,
} from './models';
import {
  createContactShadowTexture,
  createHazardStripeTexture,
  createRoadTextures,
  THEME_PALETTES,
} from './textures';
import {
  AdaptivePoint,
  FeedbackEvent,
  HudSnapshot,
  LiveStats,
  SessionConfig,
  SessionRecord,
  StimulusKind,
  TARGET_RULES,
  TargetRule,
  TapPromptState,
} from './types';

interface WorldEntity {
  id: number;
  kind: StimulusKind;
  rule: TargetRule;
  lane: number;
  baseX: number;
  swayAmp: number;
  swayPhase: number;
  swaySpeed: number;
  z: number;
  spawnedAtMs: number;
  enteredResponseWindowAtMs: number | null;
  checked: boolean;
  mesh: THREE.Group;
}

interface SpeedStreak {
  x: number;
  y: number;
  z: number;
  len: number;
  speedMult: number;
}

interface BurstParticle {
  active: boolean;
  pos: THREE.Vector3;
  vel: THREE.Vector3;
  life: number;
  maxLife: number;
  scale: number;
  color: THREE.Color;
}

const LANE_WIDTH = 2.45;
const SPAWN_Z = -96;
const PLAYER_Z = 0;
const DESPAWN_Z = 14;
const PARTICLE_COUNT = 64;
const STREAK_COUNT = 34;

const _dummy = new THREE.Object3D();
const _tempColor = new THREE.Color();

function detectSoftwareWebGL(): boolean {
  try {
    const canvas = document.createElement('canvas');
    const gl = canvas.getContext('webgl2') || canvas.getContext('webgl');
    if (!gl) return true;
    const ext = gl.getExtension('WEBGL_debug_renderer_info');
    const param = ext ? ext.UNMASKED_RENDERER_WEBGL : gl.RENDERER;
    const gpu = String(gl.getParameter(param) || '');
    gl.getExtension('WEBGL_lose_context')?.loseContext();
    return /SwiftShader|llvmpipe|softpipe|Software|Basic Render/i.test(gpu);
  } catch {
    return true;
  }
}

export interface EngineCallbacks {
  onHudUpdate: (snapshot: HudSnapshot) => void;
  onSessionComplete: (record: SessionRecord) => void;
  onContextLost: (lost: boolean) => void;
}

export class FocusDriveEngine {
  private container: HTMLElement;
  private callbacks: EngineCallbacks;
  private renderer!: THREE.WebGLRenderer;
  private scene!: THREE.Scene;
  private camera!: THREE.PerspectiveCamera;
  private pmremGenerator!: THREE.PMREMGenerator;
  private envTexture: THREE.Texture | null = null;
  private isSoftwareGl = false;

  private trackGroup = new THREE.Group();
  private entitiesGroup = new THREE.Group();
  private gateFrames: THREE.Group[] = [];
  private monoliths: THREE.InstancedMesh | null = null;
  private roadMap: THREE.CanvasTexture | null = null;
  private roadRoughnessMap: THREE.CanvasTexture | null = null;
  private contactShadowTex: THREE.CanvasTexture;
  private hazardTex: THREE.CanvasTexture;
  private sharedGeos: SharedGeometries;
  private playerRig!: PlayerRig;

  // Pooled particles & speed lines via InstancedMesh
  private particleMesh!: THREE.InstancedMesh;
  private particles: BurstParticle[] = [];
  private particleCursor = 0;
  private streakMesh!: THREE.InstancedMesh;
  private streaks: SpeedStreak[] = [];

  // Simulation state
  private mode: 'title' | 'playing' | 'paused' = 'title';
  private config: SessionConfig | null = null;
  private lanes: 5 | 7 = 5;
  private movementMode: 'analog' | 'lanes' = 'analog';
  private currentLane = 2;
  private currentX = 0;
  private targetX = 0;
  private prevX = 0;
  private analogHoldDir: -1 | 0 | 1 = 0;
  private elapsedSec = 0;
  private lastFrameMs = 0;
  private lastUiEmitMs = 0;
  private lastSpawnMs = 0;
  private nextEntityId = 1;
  private nextPromptId = 1;
  private entities: WorldEntity[] = [];

  private stats: LiveStats = createEmptyStats();
  private difficulty = 1.0;
  private activeRule: TargetRule = TARGET_RULES[0];
  private nextRuleSwitchSec = 28;
  private ruleBannerText: string | null = null;
  private ruleBannerUntilMs = 0;
  private nextTapPromptSec = 12;
  private activePrompt: TapPromptState | null = null;

  // Adaptive rolling window
  private winHits = 0;
  private winMisses = 0;
  private winFalseAlarms = 0;
  private winCorrectRejects = 0;
  private winCollisions = 0;
  private winReactionTimes: number[] = [];
  private lastAdaptiveEvalSec = 0;
  private difficultyTimeline: AdaptivePoint[] = [];

  private feedback: FeedbackEvent | null = null;
  private feedbackCounter = 1;
  private trauma = 0;
  private hitFlashTimer = 0;
  private hitFlashColor = 0x22d3ee;

  private tiltActive = false;
  private tiltMessage = 'Touch & keyboard ready';
  private tiltBaselineGamma = 0;
  private tiltCurrentGamma = 0;
  private lastRawGamma = 0;
  private lastTiltSteerMs = 0;
  private pointerDownX: number | null = null;
  private pointerLastX: number | null = null;
  private pointerMoved = false;
  private keysHeld = new Set<string>();
  private keySteerCooldown = 0;
  private worldTime = 0;
  private frameId = 0;
  private disposed = false;
  private resizeObserver: ResizeObserver | null = null;

  constructor(container: HTMLElement, callbacks: EngineCallbacks) {
    this.container = container;
    this.callbacks = callbacks;
    this.isSoftwareGl = detectSoftwareWebGL();
    this.contactShadowTex = createContactShadowTexture();
    this.hazardTex = createHazardStripeTexture();
    this.sharedGeos = createSharedGeometries();

    this.initRenderer();
    this.initScene();
    this.rebuildTrack(5, 'obsidian');
    this.initParticles();
    this.initSpeedStreaks();
    this.bindEvents();
    this.lastFrameMs = performance.now();
    // Paint frame 0 synchronously so Welcome screen always shows the live 3D track immediately
    this.renderer.render(this.scene, this.camera);
    this.scheduleNextFrame();
  }

  private initRenderer() {
    this.renderer = new THREE.WebGLRenderer({
      antialias: !this.isSoftwareGl,
      powerPreference: 'high-performance',
    });
    this.renderer.outputColorSpace = THREE.SRGBColorSpace;
    this.renderer.toneMapping = THREE.ACESFilmicToneMapping;
    this.renderer.toneMappingExposure = 1.05;
    this.renderer.setPixelRatio(
      this.isSoftwareGl ? 1 : Math.min(window.devicePixelRatio || 1, 2)
    );
    this.renderer.shadowMap.enabled = !this.isSoftwareGl;
    this.renderer.shadowMap.type = THREE.PCFSoftShadowMap;

    const w = this.container.clientWidth || window.innerWidth;
    const h = this.container.clientHeight || window.innerHeight;
    this.renderer.setSize(w, h);
    this.renderer.domElement.style.display = 'block';
    this.renderer.domElement.style.width = '100%';
    this.renderer.domElement.style.height = '100%';
    this.renderer.domElement.setAttribute('data-testid', 'focusdrive-canvas');
    this.container.appendChild(this.renderer.domElement);

    this.pmremGenerator = new THREE.PMREMGenerator(this.renderer);
    this.envTexture = this.pmremGenerator.fromScene(new RoomEnvironment(), 0.04).texture;
  }

  private initScene() {
    this.scene = new THREE.Scene();
    this.scene.environment = this.envTexture;

    const w = this.container.clientWidth || window.innerWidth;
    const h = this.container.clientHeight || window.innerHeight;
    const aspect = w / Math.max(1, h);
    this.camera = new THREE.PerspectiveCamera(this.computeTargetFov(aspect, 60), aspect, 0.1, 180);
    this.camera.position.set(1.8, 5.4, 10.2);
    this.camera.lookAt(0, 0.9, -22);

    // 3-point warm/cool lighting rig calibrated for high contrast against obsidian deck
    const keyLight = new THREE.DirectionalLight(0xfff3e0, 1.5);
    keyLight.position.set(14, 24, 16);
    if (!this.isSoftwareGl) {
      keyLight.castShadow = true;
      keyLight.shadow.mapSize.set(1024, 1024);
      keyLight.shadow.camera.near = 2;
      keyLight.shadow.camera.far = 70;
      keyLight.shadow.camera.left = -16;
      keyLight.shadow.camera.right = 16;
      keyLight.shadow.camera.top = 16;
      keyLight.shadow.camera.bottom = -16;
      keyLight.shadow.bias = -0.0005;
      keyLight.shadow.normalBias = 0.02;
    }
    this.scene.add(keyLight);

    const hemi = new THREE.HemisphereLight(0x3b82f6, 0x050912, 0.55);
    this.scene.add(hemi);

    const rim = new THREE.DirectionalLight(0x22d3ee, 1.1);
    rim.position.set(-12, 8, -24);
    this.scene.add(rim);

    // Player rig
    this.playerRig = buildPlayerVehicle(this.contactShadowTex);
    this.playerRig.group.position.set(0, 0, PLAYER_Z);
    this.scene.add(this.playerRig.group);

    this.scene.add(this.trackGroup);
    this.scene.add(this.entitiesGroup);

    if (!this.isSoftwareGl) {
      this.renderer.compile(this.scene, this.camera);
    }
  }

  private initParticles() {
    const geo = new THREE.OctahedronGeometry(0.16, 0);
    const mat = new THREE.MeshBasicMaterial({ color: 0xffffff });
    this.particleMesh = new THREE.InstancedMesh(geo, mat, PARTICLE_COUNT);
    this.particleMesh.frustumCulled = false;
    this.particles = [];
    for (let i = 0; i < PARTICLE_COUNT; i++) {
      this.particles.push({
        active: false,
        pos: new THREE.Vector3(0, -100, 0),
        vel: new THREE.Vector3(),
        life: 0,
        maxLife: 0.5,
        scale: 0,
        color: new THREE.Color(0x34d399),
      });
      _dummy.position.set(0, -100, 0);
      _dummy.scale.setScalar(0);
      _dummy.updateMatrix();
      this.particleMesh.setMatrixAt(i, _dummy.matrix);
      this.particleMesh.setColorAt(i, _tempColor.setHex(0x34d399));
    }
    this.particleMesh.instanceMatrix.needsUpdate = true;
    if (this.particleMesh.instanceColor) {
      this.particleMesh.instanceColor.needsUpdate = true;
    }
    this.scene.add(this.particleMesh);
  }

  private initSpeedStreaks() {
    const geo = new THREE.BoxGeometry(0.06, 0.06, 1);
    const mat = new THREE.MeshBasicMaterial({
      color: 0x38bdf8,
      transparent: true,
      opacity: 0.42,
    });
    this.streakMesh = new THREE.InstancedMesh(geo, mat, STREAK_COUNT);
    this.streakMesh.frustumCulled = false;
    this.streaks = [];
    for (let i = 0; i < STREAK_COUNT; i++) {
      const side = i % 2 === 0 ? -1 : 1;
      this.streaks.push({
        x: side * (7.2 + (i % 7) * 0.95),
        y: 0.8 + (i % 5) * 1.15,
        z: -Math.random() * 110 + 10,
        len: 2.2 + (i % 4) * 0.9,
        speedMult: 1.15 + (i % 3) * 0.25,
      });
    }
    this.scene.add(this.streakMesh);
  }

  private updateSpeedStreaks(dt: number, speed: number, active: boolean) {
    if (!this.streakMesh) return;
    const reduced = this.config?.settings.reducedMotion ?? false;
    const intensity = reduced ? 0 : active ? Math.min(1, (speed - 20) / 36) : 0.25;
    const mat = this.streakMesh.material as THREE.MeshBasicMaterial;
    mat.opacity = 0.08 + intensity * 0.44;
    for (let i = 0; i < STREAK_COUNT; i++) {
      const s = this.streaks[i];
      s.z += dt * speed * s.speedMult;
      if (s.z > 14) {
        s.z -= 124;
      }
      _dummy.position.set(s.x, s.y, s.z);
      _dummy.rotation.set(0, 0, 0);
      _dummy.scale.set(1, 1, s.len * (0.65 + intensity * 1.55));
      _dummy.updateMatrix();
      this.streakMesh.setMatrixAt(i, _dummy.matrix);
    }
    this.streakMesh.instanceMatrix.needsUpdate = true;
  }

  private computeTargetFov(aspect: number, baseFov: number): number {
    if (aspect < 1) {
      return Math.min(82, baseFov / Math.max(0.66, aspect * 0.98));
    }
    return baseFov;
  }

  private getMaxSteerX(): number {
    return (this.lanes * LANE_WIDTH) / 2 - 1.85;
  }

  private clearGroup(group: THREE.Group) {
    while (group.children.length > 0) {
      const child = group.children[0];
      group.remove(child);
    }
  }

  public rebuildTrack(lanes: 5 | 7, theme: SessionConfig['theme']) {
    this.lanes = lanes;
    const palette = THEME_PALETTES[theme];
    this.scene.background = new THREE.Color(palette.bg);
    this.scene.fog = new THREE.FogExp2(palette.fog, 0.0135);

    this.clearGroup(this.trackGroup);
    this.gateFrames = [];
    this.roadMap?.dispose();
    this.roadRoughnessMap?.dispose();

    const maxAniso = this.renderer.capabilities.getMaxAnisotropy();
    const { map, roughnessMap } = createRoadTextures(lanes, palette, maxAniso);
    this.roadMap = map;
    this.roadRoughnessMap = roughnessMap;

    const roadWidth = lanes * LANE_WIDTH;
    const roadLength = 150;

    // 1. Primary track deck (deep matte obsidian so bright stimuli pop sharply)
    const deckGeo = new THREE.PlaneGeometry(roadWidth, roadLength, 1, 1);
    deckGeo.rotateX(-Math.PI / 2);
    const deckMat = new THREE.MeshStandardMaterial({
      color: 0xffffff,
      map,
      roughnessMap,
      roughness: 0.9,
      metalness: 0.08,
      envMapIntensity: 0.22,
    });
    const deck = new THREE.Mesh(deckGeo, deckMat);
    deck.position.set(0, 0, -52);
    deck.receiveShadow = true;
    this.trackGroup.add(deck);

    // 2. Vast dark outer ground plane below elevated highway
    const groundGeo = new THREE.PlaneGeometry(240, 220);
    groundGeo.rotateX(-Math.PI / 2);
    const groundMat = new THREE.MeshStandardMaterial({
      color: palette.bg,
      roughness: 0.98,
      metalness: 0.0,
      envMapIntensity: 0.08,
    });
    const ground = new THREE.Mesh(groundGeo, groundMat);
    ground.position.set(0, -1.35, -55);
    this.trackGroup.add(ground);

    // 3. Guardrails + glowing accent strips
    const railMat = new THREE.MeshStandardMaterial({
      color: 0x0f172a,
      roughness: 0.72,
      metalness: 0.35,
      envMapIntensity: 0.25,
    });
    const railStripMat = new THREE.MeshStandardMaterial({
      color: palette.railEmissive,
      emissive: palette.railEmissive,
      emissiveIntensity: 1.05,
      roughness: 0.25,
      metalness: 0.5,
    });

    const halfW = roadWidth / 2;
    for (const side of [-1, 1]) {
      const rail = new THREE.Mesh(new THREE.BoxGeometry(0.45, 0.7, roadLength), railMat);
      rail.position.set(side * (halfW + 0.35), 0.35, -52);
      const strip = new THREE.Mesh(new THREE.BoxGeometry(0.14, 0.14, roadLength), railStripMat);
      strip.position.set(side * (halfW + 0.12), 0.58, -52);
      this.trackGroup.add(rail, strip);
    }

    // 4. Overhead architectural arch frames for strong speed/depth cues
    const archMat = new THREE.MeshStandardMaterial({
      color: palette.monolithColor,
      roughness: 0.72,
      metalness: 0.3,
      envMapIntensity: 0.2,
    });
    const archAccentMat = new THREE.MeshStandardMaterial({
      color: palette.railEmissive,
      emissive: palette.railEmissive,
      emissiveIntensity: 0.8,
      roughness: 0.25,
      metalness: 0.5,
    });
    const gateSpan = roadWidth + 2.4;
    for (let i = 0; i < 6; i++) {
      const gate = new THREE.Group();
      const pillarGeo = new THREE.BoxGeometry(0.55, 7.6, 0.65);
      const pL = new THREE.Mesh(pillarGeo, archMat);
      pL.position.set(-gateSpan / 2, 3.8, 0);
      const pR = new THREE.Mesh(pillarGeo, archMat);
      pR.position.set(gateSpan / 2, 3.8, 0);
      const top = new THREE.Mesh(new THREE.BoxGeometry(gateSpan + 0.55, 0.48, 0.68), archMat);
      top.position.set(0, 7.6, 0);
      const lightBar = new THREE.Mesh(
        new THREE.BoxGeometry(gateSpan - 1.2, 0.12, 0.16),
        archAccentMat
      );
      lightBar.position.set(0, 7.3, 0.26);
      gate.add(pL, pR, top, lightBar);
      gate.position.z = -i * 22 - 12;
      this.gateFrames.push(gate);
      this.trackGroup.add(gate);
    }

    // 5. Flanking distant monolith skyline silhouettes (InstancedMesh)
    const count = 44;
    const monoGeo = new THREE.BoxGeometry(1, 1, 1);
    const monoMat = new THREE.MeshStandardMaterial({
      color: palette.monolithColor,
      emissive: palette.monolithEmissive,
      emissiveIntensity: 0.35,
      roughness: 0.82,
      metalness: 0.15,
      envMapIntensity: 0.15,
    });
    const monoliths = new THREE.InstancedMesh(monoGeo, monoMat, count);
    for (let i = 0; i < count; i++) {
      const side = i % 2 === 0 ? -1 : 1;
      const dist = halfW + 9 + ((i * 13) % 24);
      const h = 6 + ((i * 19) % 26);
      const w = 2.4 + (i % 4) * 1.4;
      const z = -((i * 11) % 130) + 12;
      _dummy.position.set(side * dist, h / 2 - 1.5, z);
      _dummy.rotation.set(0, 0, 0);
      _dummy.scale.set(w, h, w);
      _dummy.updateMatrix();
      monoliths.setMatrixAt(i, _dummy.matrix);
    }
    monoliths.instanceMatrix.needsUpdate = true;
    monoliths.computeBoundingSphere();
    this.monoliths = monoliths;
    this.trackGroup.add(monoliths);

    // 6. Horizon glow landmark ring
    const horizonRing = new THREE.Mesh(
      new THREE.TorusGeometry(30, 0.7, 8, 48, Math.PI),
      new THREE.MeshBasicMaterial({
        color: palette.railEmissive,
        transparent: true,
        opacity: 0.35,
      })
    );
    horizonRing.position.set(0, -1, -108);
    this.trackGroup.add(horizonRing);
  }

  private laneToX(lane: number): number {
    return (lane - (this.lanes - 1) / 2) * LANE_WIDTH;
  }

  public startSession(config: SessionConfig, fromUserGesture = true) {
    if (fromUserGesture) focusAudio.unlock();
    focusAudio.setEnabled(config.settings.soundEnabled);

    this.config = config;
    this.movementMode = config.settings.movementMode ?? 'analog';
    this.rebuildTrack(config.lanes, config.theme);
    this.clearEntities();

    this.lanes = config.lanes;
    this.currentLane = Math.floor(config.lanes / 2);
    this.currentX = this.laneToX(this.currentLane);
    this.targetX = this.currentX;
    this.prevX = this.currentX;
    this.analogHoldDir = 0;
    this.tiltBaselineGamma = this.lastRawGamma;
    this.tiltCurrentGamma = 0;
    this.playerRig.group.position.set(this.currentX, 0, PLAYER_Z);
    this.playerRig.body.rotation.z = 0;
    this.playerRig.body.rotation.y = Math.PI;

    // Snap camera immediately so gameplay opens framed right behind the vehicle
    this.camera.fov = this.computeTargetFov(this.camera.aspect, 60);
    this.camera.updateProjectionMatrix();
    this.camera.position.set(0, 6.1, 10.6);
    this.camera.lookAt(0, 0.15, -20);

    this.elapsedSec = 0;
    this.lastSpawnMs = performance.now();
    this.lastUiEmitMs = 0;
    this.stats = createEmptyStats();
    this.difficulty = Math.max(1, Math.min(3, config.startingDifficulty));
    this.activeRule = TARGET_RULES[0];
    this.nextRuleSwitchSec = config.durationSec <= 90 ? 22 : 30;
    this.ruleBannerText = `Warm-up: Collect ${this.activeRule.label} ${this.activeRule.symbol}`;
    this.ruleBannerUntilMs = performance.now() + 3400;
    this.nextTapPromptSec = config.durationSec <= 90 ? 12 : 24;
    this.activePrompt = null;

    this.winHits = 0;
    this.winMisses = 0;
    this.winFalseAlarms = 0;
    this.winCorrectRejects = 0;
    this.winCollisions = 0;
    this.winReactionTimes = [];
    this.lastAdaptiveEvalSec = 0;
    this.difficultyTimeline = [
      { tSec: 0, level: this.difficulty, accuracy: 100, phase: 'warmup' },
    ];
    this.feedback = null;
    this.trauma = 0;
    this.keysHeld.clear();
    this.pointerDownX = null;
    this.pointerLastX = null;
    this.pointerMoved = false;

    this.mode = 'playing';
    document.body.dataset.state = 'playing';
    this.seedInitialEntities();
    this.emitHud();
  }

  public updateSettings(settings: SessionConfig['settings']) {
    if (this.config) {
      this.config = { ...this.config, settings };
    }
    this.movementMode = settings.movementMode ?? 'analog';
    focusAudio.setEnabled(settings.soundEnabled);
  }

  private seedInitialEntities() {
    const nowMs = performance.now();
    const midLane = Math.floor(this.lanes / 2);

    const targetX = this.laneToX(midLane);
    const targetMesh = buildShapeStimulus(
      this.activeRule.shape,
      this.activeRule.colorHex,
      this.activeRule.emissiveHex,
      this.sharedGeos,
      this.contactShadowTex,
      true
    );
    targetMesh.position.set(targetX, 0, -28);
    this.entitiesGroup.add(targetMesh);
    this.entities.push({
      id: this.nextEntityId++,
      kind: 'target',
      rule: this.activeRule,
      lane: midLane,
      baseX: targetX,
      swayAmp: 0,
      swayPhase: 0,
      swaySpeed: 1,
      z: -28,
      spawnedAtMs: nowMs,
      enteredResponseWindowAtMs: nowMs,
      checked: false,
      mesh: targetMesh,
    });

    const obsLane = Math.min(this.lanes - 1, midLane + 1);
    const obsX = this.laneToX(obsLane);
    const obsMesh = buildObstacleModel(this.sharedGeos, this.hazardTex, this.contactShadowTex);
    obsMesh.position.set(obsX, 0, -44);
    this.entitiesGroup.add(obsMesh);
    this.entities.push({
      id: this.nextEntityId++,
      kind: 'obstacle',
      rule: this.activeRule,
      lane: obsLane,
      baseX: obsX,
      swayAmp: 0,
      swayPhase: 0,
      swaySpeed: 1,
      z: -44,
      spawnedAtMs: nowMs,
      enteredResponseWindowAtMs: null,
      checked: false,
      mesh: obsMesh,
    });

    const distRule = pickDistractorRule(this.activeRule);
    const distLane = Math.max(0, midLane - 1);
    const distX = this.laneToX(distLane);
    const distMesh = buildShapeStimulus(
      distRule.shape,
      distRule.colorHex,
      distRule.emissiveHex,
      this.sharedGeos,
      this.contactShadowTex,
      false
    );
    distMesh.position.set(distX, 0, -36);
    this.entitiesGroup.add(distMesh);
    this.entities.push({
      id: this.nextEntityId++,
      kind: 'distractor',
      rule: distRule,
      lane: distLane,
      baseX: distX,
      swayAmp: 0,
      swayPhase: 0,
      swaySpeed: 1,
      z: -36,
      spawnedAtMs: nowMs,
      enteredResponseWindowAtMs: null,
      checked: false,
      mesh: distMesh,
    });
  }

  public setPreviewTheme(theme: SessionConfig['theme'], lanes: 5 | 7) {
    if (this.mode !== 'playing') {
      this.rebuildTrack(lanes, theme);
    }
  }

  public returnToTitle() {
    this.mode = 'title';
    this.activePrompt = null;
    this.clearEntities();
    this.currentLane = Math.floor(this.lanes / 2);
    this.currentX = 0;
    document.body.dataset.state = 'title';
  }

  public pause() {
    if (this.mode !== 'playing') return;
    this.mode = 'paused';
    this.keysHeld.clear();
    document.body.dataset.state = 'paused';
    this.emitHud();
  }

  public resume() {
    if (this.mode !== 'paused') return;
    this.mode = 'playing';
    this.lastFrameMs = performance.now();
    document.body.dataset.state = 'playing';
    this.emitHud();
  }

  public finishSession(completedFullDuration: boolean) {
    if (!this.config || this.mode === 'title') return;
    const record = buildSessionRecord(
      this.stats,
      this.config,
      Math.max(1, this.elapsedSec),
      this.difficulty,
      [
        ...this.difficultyTimeline,
        {
          tSec: Math.round(this.elapsedSec),
          level: Number(this.difficulty.toFixed(2)),
          accuracy: computeOverallAccuracyPct(this.stats),
          phase: getSessionPhase(this.elapsedSec, this.config.durationSec),
        },
      ],
      completedFullDuration
    );
    this.mode = 'title';
    this.activePrompt = null;
    this.clearEntities();
    document.body.dataset.state = 'gameover';
    focusAudio.playSessionComplete();
    this.callbacks.onSessionComplete(record);
  }

  public steer(direction: -1 | 0 | 1) {
    if (this.mode !== 'playing') return;
    if (this.movementMode === 'analog') {
      const maxX = this.getMaxSteerX();
      if (direction === 0) {
        this.targetX = 0;
        this.currentLane = Math.floor(this.lanes / 2);
      } else {
        this.targetX = THREE.MathUtils.clamp(
          this.targetX + direction * (LANE_WIDTH * 0.92),
          -maxX,
          maxX
        );
        this.currentLane = this.xToNearestLane(this.targetX);
      }
      focusAudio.playSteer();
      triggerHaptic(10, this.config?.settings.hapticsEnabled ?? false);
      return;
    }

    const prev = this.currentLane;
    if (direction === 0) {
      this.currentLane = Math.floor(this.lanes / 2);
    } else {
      this.currentLane = Math.max(0, Math.min(this.lanes - 1, this.currentLane + direction));
    }
    this.targetX = this.laneToX(this.currentLane);
    if (this.currentLane !== prev) {
      focusAudio.playSteer();
      triggerHaptic(12, this.config?.settings.hapticsEnabled ?? false);
    }
  }

  public setSteerHold(dir: -1 | 0 | 1) {
    this.analogHoldDir = dir;
    if (this.mode !== 'playing') return;
    if (this.movementMode === 'lanes' && dir !== 0) {
      this.steer(dir);
    }
  }

  public calibrateTilt() {
    this.tiltBaselineGamma = this.lastRawGamma;
    this.tiltCurrentGamma = 0;
    this.tiltMessage = this.tiltActive
      ? 'Tilt recentered (neutral set)'
      : 'Neutral angle saved';
    this.emitHud();
  }

  private xToNearestLane(x: number): number {
    const raw = Math.round(x / LANE_WIDTH + (this.lanes - 1) / 2);
    return Math.max(0, Math.min(this.lanes - 1, raw));
  }

  public handleTapPrompt() {
    if (this.mode !== 'playing' || !this.activePrompt) return;
    const prompt = this.activePrompt;
    const rt = Math.max(80, Math.round(performance.now() - prompt.spawnedAtMs));
    this.activePrompt = null;

    if (prompt.kind === 'go') {
      this.stats.tapHits++;
      this.stats.streak++;
      this.stats.bestStreak = Math.max(this.stats.bestStreak, this.stats.streak);
      this.stats.reactionTimesMs.push(rt);
      this.winHits++;
      this.winReactionTimes.push(rt);
      this.stats.score = applyScoreDelta(
        this.stats.score,
        computeScoreDelta('tap_hit', this.difficulty, this.stats.streak)
      );
      this.pushFeedback('hit', `Target tapped · ${rt} ms`);
      focusAudio.playTapHit();
      triggerHaptic(22, this.config?.settings.hapticsEnabled ?? false);
    } else {
      this.stats.tapFalseAlarms++;
      this.stats.nogoErrors++;
      this.stats.streak = 0;
      this.winFalseAlarms++;
      this.stats.score = applyScoreDelta(
        this.stats.score,
        computeScoreDelta('nogo_error', this.difficulty, 0)
      );
      this.pushFeedback('nogo_error', 'No-Go tapped');
      this.trauma = Math.min(1, this.trauma + 0.35);
      focusAudio.playNoGoError();
      triggerHaptic([35, 30, 35], this.config?.settings.hapticsEnabled ?? false);
    }
    this.emitHud();
  }

  public async enableTiltControls(): Promise<{ enabled: boolean; message: string }> {
    try {
      const DOE = DeviceOrientationEvent as typeof DeviceOrientationEvent & {
        requestPermission?: () => Promise<string>;
      };
      if (typeof DOE === 'undefined') {
        this.tiltActive = false;
        this.tiltMessage = 'Device tilt unavailable — use touch or keys';
        return { enabled: false, message: this.tiltMessage };
      }
      if (typeof DOE.requestPermission === 'function') {
        const result = await DOE.requestPermission();
        if (result !== 'granted') {
          this.tiltActive = false;
          this.tiltMessage = 'Motion permission denied — touch fallback active';
          return { enabled: false, message: this.tiltMessage };
        }
      }
      this.tiltActive = true;
      this.tiltBaselineGamma = this.lastRawGamma;
      this.tiltMessage = 'Real-time tilt active (touch fallback enabled)';
      return { enabled: true, message: this.tiltMessage };
    } catch {
      this.tiltActive = false;
      this.tiltMessage = 'Tilt unsupported on this browser — touch active';
      return { enabled: false, message: this.tiltMessage };
    }
  }

  public disableTiltControls() {
    this.tiltActive = false;
    this.tiltMessage = 'Touch & keyboard active';
  }

  private pushFeedback(kind: FeedbackEvent['kind'], text: string) {
    this.feedback = {
      id: this.feedbackCounter++,
      kind,
      text,
      timestampMs: performance.now(),
    };
  }

  private clearEntities() {
    for (const ent of this.entities) {
      this.entitiesGroup.remove(ent.mesh);
    }
    this.entities = [];
  }

  private spawnBurst(x: number, y: number, z: number, colorHex: number, count = 14) {
    const color = new THREE.Color(colorHex);
    for (let i = 0; i < count; i++) {
      const p = this.particles[this.particleCursor];
      this.particleCursor = (this.particleCursor + 1) % PARTICLE_COUNT;
      p.active = true;
      p.pos.set(x, y, z);
      const angle = (Math.PI * 2 * i) / count + (Math.random() - 0.5) * 0.4;
      const spd = 2.6 + Math.random() * 5.2;
      p.vel.set(Math.cos(angle) * spd, 1.8 + Math.random() * 4.5, Math.sin(angle) * spd);
      p.life = 0;
      p.maxLife = 0.4 + Math.random() * 0.25;
      p.scale = 0.75 + Math.random() * 0.85;
      p.color.copy(color);
    }
  }

  private spawnSingleStimulus(
    nowMs: number,
    kind: StimulusKind,
    chosenLane: number,
    zPos: number,
    swayAmp: number
  ) {
    let rule = this.activeRule;
    let mesh: THREE.Group;

    if (kind === 'target') {
      mesh = buildShapeStimulus(
        rule.shape,
        rule.colorHex,
        rule.emissiveHex,
        this.sharedGeos,
        this.contactShadowTex,
        true
      );
    } else if (kind === 'distractor') {
      rule = pickDistractorRule(this.activeRule);
      mesh = buildShapeStimulus(
        rule.shape,
        rule.colorHex,
        rule.emissiveHex,
        this.sharedGeos,
        this.contactShadowTex,
        false
      );
    } else if (kind === 'nogo') {
      mesh = buildNoGoStimulus(this.sharedGeos, this.contactShadowTex);
    } else {
      mesh = buildObstacleModel(this.sharedGeos, this.hazardTex, this.contactShadowTex);
    }

    const baseX = this.laneToX(chosenLane);
    mesh.position.set(baseX, 0, zPos);
    this.entitiesGroup.add(mesh);

    const isSwaying = kind !== 'obstacle' && swayAmp > 0.05 && Math.random() < 0.65;
    this.entities.push({
      id: this.nextEntityId++,
      kind,
      rule,
      lane: chosenLane,
      baseX,
      swayAmp: isSwaying ? swayAmp : 0,
      swayPhase: Math.random() * Math.PI * 2,
      swaySpeed: 1.4 + Math.random() * 1.1,
      z: zPos,
      spawnedAtMs: nowMs,
      enteredResponseWindowAtMs: null,
      checked: false,
      mesh,
    });
  }

  private spawnEntity(nowMs: number) {
    if (!this.config) return;
    const phase = getSessionPhase(this.elapsedSec, this.config.durationSec);
    const params = computeDifficultyParams(this.difficulty, phase);

    const kind = rollStimulusKind(params);
    const lane = Math.floor(Math.random() * this.lanes);

    // Prevent two entities from overlapping the exact same lane & spawn row
    const recentSameLane = this.entities.some((e) => e.lane === lane && e.z < SPAWN_Z + 12);
    const chosenLane = recentSameLane ? (lane + 2) % this.lanes : lane;
    this.spawnSingleStimulus(nowMs, kind, chosenLane, SPAWN_Z, params.swayAmplitude);

    // Progressive dual/wave spawns at higher difficulty (always keeping navigable space open)
    if (params.doubleSpawnChance > 0 && Math.random() < params.doubleSpawnChance) {
      let secondLane = (chosenLane + 1 + Math.floor(Math.random() * (this.lanes - 2))) % this.lanes;
      if (secondLane === chosenLane) secondLane = (chosenLane + 2) % this.lanes;
      let secondKind = rollStimulusKind(params);
      // Avoid pairing two blocking hazards adjacent to each other across narrow lanes
      if (kind === 'obstacle' && secondKind === 'obstacle') {
        secondKind = Math.random() < 0.55 ? 'target' : 'distractor';
      }
      this.spawnSingleStimulus(nowMs, secondKind, secondLane, SPAWN_Z - 4, params.swayAmplitude);
    }
  }

  private emitHud() {
    if (!this.config) return;
    const nowMs = performance.now();
    const phase = getSessionPhase(this.elapsedSec, this.config.durationSec);
    const remainingSec = Math.max(0, this.config.durationSec - this.elapsedSec);
    const maxSteer = Math.max(1, this.getMaxSteerX());
    this.callbacks.onHudUpdate({
      phase,
      elapsedSec: this.elapsedSec,
      remainingSec,
      score: this.stats.score,
      streak: this.stats.streak,
      difficulty: this.difficulty,
      accuracy: computeOverallAccuracyPct(this.stats),
      activeRule: this.activeRule,
      ruleBannerText: nowMs < this.ruleBannerUntilMs ? this.ruleBannerText : null,
      activePrompt: this.activePrompt,
      stats: {
        targetHits: this.stats.targetHits + this.stats.tapHits,
        targetMisses: this.stats.targetMisses + this.stats.tapMisses,
        falseAlarms: this.stats.distractorFalseAlarms + this.stats.tapFalseAlarms,
        nogoErrors: this.stats.nogoErrors,
        collisions: this.stats.collisions,
        avgRtMs: computeMean(this.stats.reactionTimesMs),
      },
      feedback:
        this.feedback && nowMs - this.feedback.timestampMs < 1300 ? this.feedback : null,
      lane: this.currentLane,
      lanes: this.lanes,
      lateralNorm: Number(THREE.MathUtils.clamp(this.currentX / maxSteer, -1, 1).toFixed(3)),
      tiltActive: this.tiltActive,
      tiltMessage: this.tiltMessage,
    });
  }

  private updateSimulation(dt: number, nowMs: number) {
    this.worldTime += dt;
    const reduced = this.config?.settings.reducedMotion ?? false;

    if (this.mode !== 'playing' || !this.config) {
      // Live world showcase camera tour on welcome / setup screens
      const roadSpeed = reduced ? 0.3 : 1.15;
      if (this.roadMap) this.roadMap.offset.y = (this.roadMap.offset.y - dt * roadSpeed) % 1;
      if (this.roadRoughnessMap) {
        this.roadRoughnessMap.offset.y = (this.roadRoughnessMap.offset.y - dt * roadSpeed) % 1;
      }
      for (const gate of this.gateFrames) {
        gate.position.z += dt * (reduced ? 6 : 16);
        if (gate.position.z > 14) gate.position.z -= 132;
      }
      const hoverY = reduced ? 0.62 : 0.62 + Math.sin(this.worldTime * 2.2) * 0.08;
      this.playerRig.body.position.y = hoverY;
      this.playerRig.group.position.x = Math.sin(this.worldTime * 0.45) * 1.1;
      this.playerRig.body.rotation.z = Math.cos(this.worldTime * 0.45) * -0.09;
      this.camera.position.x = THREE.MathUtils.damp(
        this.camera.position.x,
        -2.6 + Math.sin(this.worldTime * 0.35) * 1.2,
        2.5,
        dt
      );
      this.camera.position.y = THREE.MathUtils.damp(this.camera.position.y, 4.9, 2.5, dt);
      this.camera.position.z = THREE.MathUtils.damp(this.camera.position.z, 9.8, 2.5, dt);
      this.camera.lookAt(-1.2, 0.9, -22);
      this.updateSpeedStreaks(dt, reduced ? 8 : 20, false);
      this.updateParticles(dt);
      return;
    }

    // Active training simulation
    this.elapsedSec += dt;
    const phase = getSessionPhase(this.elapsedSec, this.config.durationSec);
    if (this.elapsedSec >= this.config.durationSec) {
      this.finishSession(true);
      return;
    }

    const params = computeDifficultyParams(this.difficulty, phase);

    // Continuous analog steering or discrete lane step cooldown
    const steerSens = this.config.settings.steerSensitivity; // 1..10
    const maxSteerX = this.getMaxSteerX();
    const keyDir =
      this.keysHeld.has('ArrowLeft') || this.keysHeld.has('KeyA')
        ? -1
        : this.keysHeld.has('ArrowRight') || this.keysHeld.has('KeyD')
          ? 1
          : 0;
    const activeInputDir = keyDir !== 0 ? keyDir : this.analogHoldDir;

    if (this.movementMode === 'analog') {
      if (activeInputDir !== 0) {
        const steerSpeed = 8.5 + steerSens * 1.45; // smooth responsive glide across space
        this.targetX = THREE.MathUtils.clamp(
          this.targetX + activeInputDir * steerSpeed * dt,
          -maxSteerX,
          maxSteerX
        );
      } else if (this.tiltActive) {
        const tiltSens = this.config.settings.tiltSensitivity ?? 6;
        const relGamma = this.tiltCurrentGamma - this.tiltBaselineGamma;
        const deadzone = 1.8;
        const maxAngle = Math.max(10, 30 - tiltSens * 1.8);
        const norm =
          Math.abs(relGamma) < deadzone
            ? 0
            : THREE.MathUtils.clamp(
                (relGamma - Math.sign(relGamma) * deadzone) / (maxAngle - deadzone),
                -1,
                1
              );
        this.targetX = norm * maxSteerX;
      }
      this.currentLane = this.xToNearestLane(this.targetX);
    } else {
      const repeatInterval = Math.max(0.09, 0.24 - steerSens * 0.013);
      this.keySteerCooldown = Math.max(0, this.keySteerCooldown - dt);
      if (this.keySteerCooldown <= 0 && activeInputDir !== 0) {
        this.steer(activeInputDir as -1 | 1);
        this.keySteerCooldown = repeatInterval;
      }
      this.targetX = this.laneToX(this.currentLane);
    }

    // Rule switching (cognitive flexibility) in training phase
    if (phase === 'training' && this.elapsedSec >= this.nextRuleSwitchSec) {
      this.activeRule = pickNextTargetRule(this.activeRule);
      this.stats.ruleSwitches++;
      this.nextRuleSwitchSec = this.elapsedSec + params.ruleSwitchIntervalSec;
      this.ruleBannerText = `Rule Change: Collect ${this.activeRule.label} ${this.activeRule.symbol}`;
      this.ruleBannerUntilMs = nowMs + 3600;
      this.pushFeedback('rule_switch', `New rule: ${this.activeRule.shortLabel}`);
      focusAudio.playRuleSwitch();
      triggerHaptic([20, 40, 20], this.config.settings.hapticsEnabled);

      // Update track accent color subtly for rule awareness
      this.playerRig.wingMat.color.set(this.activeRule.colorHex);
      this.playerRig.wingMat.emissive.set(this.activeRule.emissiveHex);
    }

    // Dual-task tap prompt (optional setting, enabled by default)
    if (
      this.config.settings.tapPromptsEnabled &&
      phase === 'training' &&
      !this.activePrompt &&
      this.elapsedSec >= this.nextTapPromptSec
    ) {
      const isNoGo = Math.random() < 0.28;
      const durationMs = params.promptDurationMs;
      this.activePrompt = {
        id: this.nextPromptId++,
        kind: isNoGo ? 'nogo' : 'go',
        rule: this.activeRule,
        side: Math.random() < 0.5 ? 'left' : 'right',
        topPct: 30 + Math.round(Math.random() * 14),
        spawnedAtMs: nowMs,
        expiresAtMs: nowMs + durationMs,
        durationMs,
      };
      focusAudio.playPromptAppear(isNoGo);
      this.nextTapPromptSec = this.elapsedSec + params.tapPromptIntervalSec;
    }

    // Expire active tap prompt
    if (this.activePrompt && nowMs >= this.activePrompt.expiresAtMs) {
      const expired = this.activePrompt;
      this.activePrompt = null;
      if (expired.kind === 'go') {
        this.stats.tapMisses++;
        this.stats.streak = 0;
        this.winMisses++;
        this.pushFeedback('miss', 'Tap target missed');
      } else {
        this.stats.nogoCorrectRejects++;
        this.winCorrectRejects++;
      }
    }

    // Scroll track surface & overhead gates
    const uvSpeed = params.speed * 0.048;
    if (this.roadMap) this.roadMap.offset.y = (this.roadMap.offset.y - dt * uvSpeed) % 1;
    if (this.roadRoughnessMap) {
      this.roadRoughnessMap.offset.y = (this.roadRoughnessMap.offset.y - dt * uvSpeed) % 1;
    }
    for (const gate of this.gateFrames) {
      gate.position.z += dt * params.speed;
      if (gate.position.z > 14) gate.position.z -= 132;
    }

    // Silky-smooth continuous vehicle lateral damping & aerodynamic banking
    this.prevX = this.currentX;
    const dampLambda = this.movementMode === 'analog' ? 12 + steerSens * 1.35 : 9 + steerSens * 1.1;
    this.currentX = THREE.MathUtils.damp(this.currentX, this.targetX, dampLambda, dt);
    const vx = (this.currentX - this.prevX) / Math.max(0.001, dt);
    this.playerRig.group.position.x = this.currentX;
    this.playerRig.body.rotation.z = THREE.MathUtils.damp(
      this.playerRig.body.rotation.z,
      THREE.MathUtils.clamp(-vx * 0.028, -0.38, 0.38),
      14,
      dt
    );
    this.playerRig.body.rotation.y = THREE.MathUtils.damp(
      this.playerRig.body.rotation.y,
      Math.PI + THREE.MathUtils.clamp(-vx * 0.014, -0.16, 0.16),
      14,
      dt
    );
    this.playerRig.body.position.y = reduced
      ? 0.58
      : 0.58 + Math.sin(this.worldTime * 4.5) * 0.055;

    // Thruster pulse
    const pulse = 0.85 + Math.sin(this.worldTime * 28) * 0.2;
    this.playerRig.thrusterLeft.scale.set(1, 1, pulse);
    this.playerRig.thrusterRight.scale.set(1, 1, pulse);

    // Hit flash decay
    if (this.hitFlashTimer > 0) {
      this.hitFlashTimer = Math.max(0, this.hitFlashTimer - dt);
      this.playerRig.hitFlashMat.color.setHex(this.hitFlashColor);
      this.playerRig.hitFlashMat.emissive.setHex(this.hitFlashColor);
      this.playerRig.hitFlashMat.emissiveIntensity = 1.6;
    } else {
      this.playerRig.hitFlashMat.color.setHex(0x38bdf8);
      this.playerRig.hitFlashMat.emissive.setHex(0x0ea5e9);
      this.playerRig.hitFlashMat.emissiveIntensity = 0.9;
    }

    // Spawn stimuli
    if (nowMs - this.lastSpawnMs >= params.spawnIntervalMs) {
      this.lastSpawnMs = nowMs;
      this.spawnEntity(nowMs);
    }

    // Update entities & resolve collisions at PLAYER_Z
    for (let i = this.entities.length - 1; i >= 0; i--) {
      const ent = this.entities[i];
      ent.z += params.speed * dt;
      ent.mesh.position.z = ent.z;

      // Subtle lateral drift at higher adaptive levels (never pushes off-track)
      if (ent.swayAmp > 0 && !reduced) {
        const swayX = ent.baseX + Math.sin(this.worldTime * ent.swaySpeed + ent.swayPhase) * ent.swayAmp;
        ent.mesh.position.x = THREE.MathUtils.clamp(swayX, -maxSteerX + 0.25, maxSteerX - 0.25);
      }

      // Spin non-obstacle stimuli
      if (ent.kind !== 'obstacle') {
        const spinner = ent.mesh.getObjectByName('spinner');
        if (spinner && !reduced) {
          spinner.rotation.y += dt * 1.9;
          spinner.position.y = 1.04 + Math.sin(this.worldTime * 3.2 + ent.id) * 0.14;
        }
      }

      // Mark when target enters visible response window for RT tracking
      if (ent.enteredResponseWindowAtMs === null && ent.z >= -48) {
        ent.enteredResponseWindowAtMs = nowMs;
      }

      // Resolve passing the player line using live mesh X position for fair analog space
      if (!ent.checked && ent.z >= PLAYER_Z - 1.15) {
        ent.checked = true;
        const hitRadius = this.movementMode === 'analog' ? 1.55 : LANE_WIDTH * 0.56;
        const laneHit = Math.abs(this.currentX - ent.mesh.position.x) < hitRadius;

        if (ent.kind === 'target') {
          if (laneHit) {
            this.stats.targetHits++;
            this.stats.streak++;
            this.stats.bestStreak = Math.max(this.stats.bestStreak, this.stats.streak);
            this.winHits++;
            if (ent.enteredResponseWindowAtMs !== null) {
              const rt = Math.min(3500, Math.max(120, Math.round(nowMs - ent.enteredResponseWindowAtMs)));
              this.stats.reactionTimesMs.push(rt);
              this.winReactionTimes.push(rt);
            }
            const delta = computeScoreDelta('target_hit', this.difficulty, this.stats.streak);
            this.stats.score = applyScoreDelta(this.stats.score, delta);
            this.pushFeedback('hit', `+${delta} ${ent.rule.shortLabel}`);
            this.hitFlashColor = new THREE.Color(ent.rule.colorHex).getHex();
            this.hitFlashTimer = 0.12;
            this.spawnBurst(this.currentX, 1.0, PLAYER_Z, this.hitFlashColor, 12);
            focusAudio.playTargetHit(this.stats.streak);
            triggerHaptic(18, this.config.settings.hapticsEnabled);
            ent.mesh.visible = false;
          } else {
            this.stats.targetMisses++;
            this.stats.streak = 0;
            this.winMisses++;
            this.pushFeedback('miss', 'Target missed');
          }
        } else if (ent.kind === 'distractor') {
          if (laneHit) {
            this.stats.distractorFalseAlarms++;
            this.stats.streak = 0;
            this.winFalseAlarms++;
            this.stats.score = applyScoreDelta(
              this.stats.score,
              computeScoreDelta('distractor_fa', this.difficulty, 0)
            );
            this.pushFeedback('false_alarm', 'Distractor hit');
            this.hitFlashColor = 0xf59e0b;
            this.hitFlashTimer = 0.18;
            this.trauma = Math.min(1, this.trauma + 0.25);
            this.spawnBurst(this.currentX, 1.0, PLAYER_Z, 0xf59e0b, 10);
            focusAudio.playFalseAlarm();
            triggerHaptic(30, this.config.settings.hapticsEnabled);
            ent.mesh.visible = false;
          } else {
            this.stats.distractorCorrectRejects++;
            this.winCorrectRejects++;
          }
        } else if (ent.kind === 'nogo') {
          if (laneHit) {
            this.stats.nogoErrors++;
            this.stats.streak = 0;
            this.winFalseAlarms++;
            this.stats.score = applyScoreDelta(
              this.stats.score,
              computeScoreDelta('nogo_error', this.difficulty, 0)
            );
            this.pushFeedback('nogo_error', 'No-Go collected');
            this.hitFlashColor = 0xf43f5e;
            this.hitFlashTimer = 0.25;
            this.trauma = Math.min(1, this.trauma + 0.5);
            this.spawnBurst(this.currentX, 1.0, PLAYER_Z, 0xf43f5e, 18);
            focusAudio.playNoGoError();
            triggerHaptic([40, 30, 40], this.config.settings.hapticsEnabled);
            ent.mesh.visible = false;
          } else {
            this.stats.nogoCorrectRejects++;
            this.winCorrectRejects++;
          }
        } else if (ent.kind === 'obstacle') {
          if (laneHit) {
            this.stats.collisions++;
            this.stats.streak = 0;
            this.winCollisions++;
            this.stats.score = applyScoreDelta(
              this.stats.score,
              computeScoreDelta('collision', this.difficulty, 0)
            );
            this.pushFeedback('collision', 'Obstacle collision');
            this.hitFlashColor = 0xf43f5e;
            this.hitFlashTimer = 0.3;
            this.trauma = Math.min(1, this.trauma + 0.72);
            this.spawnBurst(this.currentX, 1.0, PLAYER_Z, 0xf43f5e, 22);
            focusAudio.playCollision();
            triggerHaptic([60, 40, 60], this.config.settings.hapticsEnabled);
          } else {
            this.stats.obstaclesDodged++;
          }
        }
      }

      if (ent.z > DESPAWN_Z) {
        this.entitiesGroup.remove(ent.mesh);
        this.entities.splice(i, 1);
      }
    }

    // Adaptive difficulty rolling window evaluation every 10 seconds in training phase
    if (phase === 'training' && this.elapsedSec - this.lastAdaptiveEvalSec >= 10) {
      this.lastAdaptiveEvalSec = this.elapsedSec;
      const decision = evaluateAdaptiveDifficulty(this.difficulty, {
        hits: this.winHits,
        misses: this.winMisses,
        falseAlarms: this.winFalseAlarms,
        correctRejects: this.winCorrectRejects,
        collisions: this.winCollisions,
        avgReactionMs: computeMean(this.winReactionTimes),
        elapsedSec: this.elapsedSec,
      });
      this.difficulty = decision.nextLevel;
      this.difficultyTimeline.push({
        tSec: Math.round(this.elapsedSec),
        level: Number(this.difficulty.toFixed(2)),
        accuracy: computeOverallAccuracyPct(this.stats),
        phase,
      });
      // Reset rolling window
      this.winHits = 0;
      this.winMisses = 0;
      this.winFalseAlarms = 0;
      this.winCorrectRejects = 0;
      this.winCollisions = 0;
      this.winReactionTimes = [];
    }

    // Camera follow with FOV speed kick, portrait mobile framing, and decaying trauma shake
    const baseSpeedFov = reduced ? 60 : 60 + (this.difficulty - 1) * 1.4;
    const targetFov = this.computeTargetFov(this.camera.aspect, baseSpeedFov);
    if (Math.abs(this.camera.fov - targetFov) > 0.05) {
      this.camera.fov = THREE.MathUtils.damp(this.camera.fov, targetFov, 4, dt);
      this.camera.updateProjectionMatrix();
    }

    this.trauma = Math.max(0, this.trauma - dt * 1.9);
    const shakeAmt = reduced ? 0 : this.trauma * this.trauma * 0.42;
    const shakeX = (Math.random() - 0.5) * shakeAmt;
    const shakeY = (Math.random() - 0.5) * shakeAmt;

    this.camera.position.x =
      THREE.MathUtils.damp(this.camera.position.x, this.currentX * 0.48, 6, dt) + shakeX;
    this.camera.position.y = THREE.MathUtils.damp(this.camera.position.y, 6.2, 5, dt) + shakeY;
    this.camera.position.z = THREE.MathUtils.damp(this.camera.position.z, 10.6, 5, dt);
    this.camera.lookAt(this.currentX * 0.34, 0.15, -20);

    this.updateSpeedStreaks(dt, params.speed, true);
    this.updateParticles(dt);

    // Throttled HUD updates (<= 10 Hz)
    if (nowMs - this.lastUiEmitMs >= 120) {
      this.lastUiEmitMs = nowMs;
      this.emitHud();
    }
  }

  private updateParticles(dt: number) {
    let anyChanged = false;
    for (let i = 0; i < PARTICLE_COUNT; i++) {
      const p = this.particles[i];
      if (!p.active) continue;
      anyChanged = true;
      p.life += dt;
      if (p.life >= p.maxLife) {
        p.active = false;
        _dummy.position.set(0, -100, 0);
        _dummy.scale.setScalar(0);
      } else {
        p.vel.y -= 11 * dt;
        p.pos.addScaledVector(p.vel, dt);
        const s = p.scale * (1 - p.life / p.maxLife);
        _dummy.position.copy(p.pos);
        _dummy.rotation.set(p.life * 6, p.life * 5, 0);
        _dummy.scale.setScalar(s);
        this.particleMesh.setColorAt(i, p.color);
      }
      _dummy.updateMatrix();
      this.particleMesh.setMatrixAt(i, _dummy.matrix);
    }
    if (anyChanged) {
      this.particleMesh.instanceMatrix.needsUpdate = true;
      if (this.particleMesh.instanceColor) {
        this.particleMesh.instanceColor.needsUpdate = true;
      }
    }
  }

  private scheduleNextFrame() {
    if (this.disposed) return;
    if (this.isSoftwareGl) {
      const gl = this.renderer.getContext() as WebGL2RenderingContext;
      const sync = gl.fenceSync ? gl.fenceSync(gl.SYNC_GPU_COMMANDS_COMPLETE, 0) : null;
      gl.flush();
      const poll = () => {
        if (this.disposed) return;
        const state = sync && gl.getSyncParameter ? gl.getSyncParameter(sync, gl.SYNC_STATUS) : gl.SIGNALED;
        if (state === gl.UNSIGNALED) {
          this.frameId = window.setTimeout(poll, 5);
        } else {
          if (sync && gl.deleteSync) gl.deleteSync(sync);
          this.frameId = window.setTimeout(this.tick, 80);
        }
      };
      this.frameId = window.setTimeout(poll, 5);
    } else {
      this.frameId = requestAnimationFrame(this.tick);
    }
  }

  private tick = () => {
    if (this.disposed) return;
    const nowMs = performance.now();
    const rawDt = (nowMs - this.lastFrameMs) / 1000;
    this.lastFrameMs = nowMs;
    const dt = Math.min(0.05, Math.max(0.001, rawDt));

    if (this.mode !== 'paused') {
      this.updateSimulation(dt, nowMs);
    }
    this.renderer.render(this.scene, this.camera);
    this.scheduleNextFrame();
  };

  private handleKeyDown = (e: KeyboardEvent) => {
    if (this.mode !== 'playing') return;
    if (['ArrowLeft', 'ArrowRight', 'Space', ' '].includes(e.key) || e.code === 'Space') {
      e.preventDefault();
    }
    if (this.movementMode === 'lanes') {
      if ((e.key === 'ArrowLeft' || e.key.toLowerCase() === 'a') && !this.keysHeld.has(e.code)) {
        this.steer(-1);
        this.keySteerCooldown = 0.22;
      }
      if ((e.key === 'ArrowRight' || e.key.toLowerCase() === 'd') && !this.keysHeld.has(e.code)) {
        this.steer(1);
        this.keySteerCooldown = 0.22;
      }
    }
    if (e.code === 'Space') {
      this.handleTapPrompt();
    }
    this.keysHeld.add(e.code);
  };

  private handleKeyUp = (e: KeyboardEvent) => {
    this.keysHeld.delete(e.code);
  };

  private handleBlur = () => {
    this.keysHeld.clear();
    this.analogHoldDir = 0;
  };

  private handleOrientation = (e: DeviceOrientationEvent) => {
    if (e.gamma === null) return;
    this.lastRawGamma = e.gamma;
    if (!this.tiltActive || this.mode !== 'playing') return;

    if (this.movementMode === 'analog') {
      // Smooth continuous tilt tracking in real-time space
      this.tiltCurrentGamma = THREE.MathUtils.lerp(this.tiltCurrentGamma, e.gamma, 0.35);
      return;
    }

    const now = performance.now();
    const sens = this.config?.settings.tiltSensitivity ?? 6; // 1..10
    const rel = e.gamma - this.tiltBaselineGamma;
    const threshold = Math.max(5, 18 - sens * 1.15);
    const cooldown = Math.max(150, 320 - sens * 15);
    if (now - this.lastTiltSteerMs < cooldown) return;
    if (rel < -threshold) {
      this.steer(-1);
      this.lastTiltSteerMs = now;
    } else if (rel > threshold) {
      this.steer(1);
      this.lastTiltSteerMs = now;
    }
  };

  private handlePointerDown = (e: PointerEvent) => {
    if (this.mode !== 'playing') return;
    this.pointerDownX = e.clientX;
    this.pointerLastX = e.clientX;
    this.pointerMoved = false;
  };

  private handlePointerMove = (e: PointerEvent) => {
    if (this.mode !== 'playing' || this.pointerLastX === null || this.movementMode !== 'analog') return;
    const dx = e.clientX - this.pointerLastX;
    if (Math.abs(e.clientX - (this.pointerDownX ?? e.clientX)) > 6) {
      this.pointerMoved = true;
    }
    this.pointerLastX = e.clientX;
    const width = Math.max(280, this.container.clientWidth || window.innerWidth);
    const sens = this.config?.settings.steerSensitivity ?? 7;
    const maxSteerX = this.getMaxSteerX();
    const deltaWorld = (dx / width) * maxSteerX * (1.85 + sens * 0.14);
    this.targetX = THREE.MathUtils.clamp(this.targetX + deltaWorld, -maxSteerX, maxSteerX);
  };

  private handlePointerUp = (e: PointerEvent) => {
    if (this.mode !== 'playing' || this.pointerDownX === null) return;
    const dx = e.clientX - this.pointerDownX;
    const moved = this.pointerMoved;
    this.pointerDownX = null;
    this.pointerLastX = null;
    this.pointerMoved = false;
    if (this.movementMode === 'lanes' && Math.abs(dx) > 36) {
      this.steer(dx > 0 ? 1 : -1);
    } else if (this.movementMode === 'analog' && !moved && Math.abs(dx) > 36) {
      this.steer(dx > 0 ? 1 : -1);
    }
  };

  private handleContextLost = (e: Event) => {
    e.preventDefault();
    this.callbacks.onContextLost(true);
  };

  private handleContextRestored = () => {
    this.callbacks.onContextLost(false);
  };

  private bindEvents() {
    window.addEventListener('keydown', this.handleKeyDown);
    window.addEventListener('keyup', this.handleKeyUp);
    window.addEventListener('blur', this.handleBlur);
    window.addEventListener('deviceorientation', this.handleOrientation);
    this.renderer.domElement.addEventListener('pointerdown', this.handlePointerDown);
    this.renderer.domElement.addEventListener('pointermove', this.handlePointerMove);
    this.renderer.domElement.addEventListener('pointerup', this.handlePointerUp);
    this.renderer.domElement.addEventListener('pointercancel', this.handlePointerUp);
    this.renderer.domElement.addEventListener('webglcontextlost', this.handleContextLost);
    this.renderer.domElement.addEventListener('webglcontextrestored', this.handleContextRestored);

    this.resizeObserver = new ResizeObserver(() => {
      if (this.disposed) return;
      const w = this.container.clientWidth || window.innerWidth;
      const h = this.container.clientHeight || window.innerHeight;
      this.camera.aspect = w / Math.max(1, h);
      this.camera.fov = this.computeTargetFov(this.camera.aspect, 60);
      this.camera.updateProjectionMatrix();
      this.renderer.setSize(w, h);
    });
    this.resizeObserver.observe(this.container);
  }

  public dispose() {
    this.disposed = true;
    cancelAnimationFrame(this.frameId);
    window.clearTimeout(this.frameId);
    window.removeEventListener('keydown', this.handleKeyDown);
    window.removeEventListener('keyup', this.handleKeyUp);
    window.removeEventListener('blur', this.handleBlur);
    window.removeEventListener('deviceorientation', this.handleOrientation);
    this.renderer.domElement.removeEventListener('pointerdown', this.handlePointerDown);
    this.renderer.domElement.removeEventListener('pointermove', this.handlePointerMove);
    this.renderer.domElement.removeEventListener('pointerup', this.handlePointerUp);
    this.renderer.domElement.removeEventListener('pointercancel', this.handlePointerUp);
    this.renderer.domElement.removeEventListener('webglcontextlost', this.handleContextLost);
    this.renderer.domElement.removeEventListener('webglcontextrestored', this.handleContextRestored);
    this.resizeObserver?.disconnect();
    this.roadMap?.dispose();
    this.roadRoughnessMap?.dispose();
    this.contactShadowTex.dispose();
    this.hazardTex.dispose();
    this.envTexture?.dispose();
    this.pmremGenerator.dispose();
    this.renderer.dispose();
    if (this.renderer.domElement.parentNode === this.container) {
      this.container.removeChild(this.renderer.domElement);
    }
  }
}
