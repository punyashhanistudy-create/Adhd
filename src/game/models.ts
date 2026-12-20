import * as THREE from 'three';
import { StimulusShape } from './types';

export interface PlayerRig {
  group: THREE.Group;
  body: THREE.Group;
  thrusterLeft: THREE.Mesh;
  thrusterRight: THREE.Mesh;
  hitFlashMat: THREE.MeshStandardMaterial;
  hullMat: THREE.MeshStandardMaterial;
  wingMat: THREE.MeshStandardMaterial;
  shadowDisc: THREE.Mesh;
}

/**
 * Composite 10-part futuristic hover-vehicle with varied PBR roughness/metalness.
 */
export function buildPlayerVehicle(contactShadowTex: THREE.CanvasTexture): PlayerRig {
  const group = new THREE.Group();
  const body = new THREE.Group();
  body.position.y = 0.62;
  // Local +Z nose in ExtrudeGeometry is rotated to face downrange (-Z)
  body.rotation.y = Math.PI;
  group.add(body);

  // Materials with strong roughness/metalness contrast
  const hullMat = new THREE.MeshStandardMaterial({
    color: 0xdbeafe,
    roughness: 0.36,
    metalness: 0.58,
  });
  const chassisDarkMat = new THREE.MeshStandardMaterial({
    color: 0x0f172a,
    roughness: 0.78,
    metalness: 0.3,
  });
  const canopyMat = new THREE.MeshPhysicalMaterial({
    color: 0x081e36,
    roughness: 0.1,
    metalness: 0.18,
    clearcoat: 1.0,
    clearcoatRoughness: 0.08,
  });
  const wingMat = new THREE.MeshStandardMaterial({
    color: 0x22d3ee,
    emissive: 0x06b6d4,
    emissiveIntensity: 0.85,
    roughness: 0.28,
    metalness: 0.72,
  });
  const thrusterMat = new THREE.MeshBasicMaterial({
    color: 0x67e8f9,
  });
  const hitFlashMat = new THREE.MeshStandardMaterial({
    color: 0x38bdf8,
    emissive: 0x0ea5e9,
    emissiveIntensity: 1.1,
    roughness: 0.22,
    metalness: 0.45,
  });

  // 1. Primary sculpted nose/hull extrusion (beveled)
  const hullShape = new THREE.Shape();
  hullShape.moveTo(0, 1.45);
  hullShape.lineTo(0.46, 0.35);
  hullShape.lineTo(0.58, -0.78);
  hullShape.lineTo(0.34, -1.06);
  hullShape.lineTo(-0.34, -1.06);
  hullShape.lineTo(-0.58, -0.78);
  hullShape.lineTo(-0.46, 0.35);
  hullShape.closePath();

  const hullGeo = new THREE.ExtrudeGeometry(hullShape, {
    depth: 0.3,
    bevelEnabled: true,
    bevelThickness: 0.07,
    bevelSize: 0.06,
    bevelSegments: 2,
  });
  hullGeo.rotateX(Math.PI / 2);
  hullGeo.translate(0, 0.15, 0);
  const hullMesh = new THREE.Mesh(hullGeo, hullMat);
  hullMesh.castShadow = true;
  hullMesh.receiveShadow = true;
  body.add(hullMesh);

  // 2. Under-chassis keel plate
  const keelMesh = new THREE.Mesh(new THREE.BoxGeometry(0.76, 0.16, 1.6), chassisDarkMat);
  keelMesh.position.set(0, -0.18, -0.1);
  body.add(keelMesh);

  // 3. Tinted glossy cockpit canopy
  const canopyGeo = new THREE.SphereGeometry(0.34, 16, 12);
  canopyGeo.scale(0.95, 0.56, 2.1);
  const canopyMesh = new THREE.Mesh(canopyGeo, canopyMat);
  canopyMesh.position.set(0, 0.24, 0.06);
  body.add(canopyMesh);

  // 4 & 5. Swept lateral wing pylons
  const wingGeo = new THREE.BoxGeometry(0.72, 0.1, 0.78);
  const leftWing = new THREE.Mesh(wingGeo, chassisDarkMat);
  leftWing.position.set(-0.82, -0.04, -0.35);
  leftWing.rotation.z = 0.14;
  leftWing.rotation.y = 0.26;
  leftWing.castShadow = true;
  body.add(leftWing);

  const rightWing = new THREE.Mesh(wingGeo, chassisDarkMat);
  rightWing.position.set(0.82, -0.04, -0.35);
  rightWing.rotation.z = -0.14;
  rightWing.rotation.y = -0.26;
  rightWing.castShadow = true;
  body.add(rightWing);

  // 6 & 7. Wingtip accent trim blades
  const bladeGeo = new THREE.BoxGeometry(0.11, 0.22, 0.96);
  const leftBlade = new THREE.Mesh(bladeGeo, wingMat);
  leftBlade.position.set(-1.18, 0.05, -0.46);
  leftBlade.castShadow = true;
  body.add(leftBlade);

  const rightBlade = new THREE.Mesh(bladeGeo, wingMat);
  rightBlade.position.set(1.18, 0.05, -0.46);
  rightBlade.castShadow = true;
  body.add(rightBlade);

  // 8. Center forward intake accent bar
  const noseStrip = new THREE.Mesh(new THREE.BoxGeometry(0.24, 0.06, 0.72), hitFlashMat);
  noseStrip.position.set(0, 0.18, 0.72);
  body.add(noseStrip);

  // 9 & 10. Twin rear thruster rings & glowing plasma cores
  const ringGeo = new THREE.TorusGeometry(0.19, 0.048, 8, 16);
  const coreGeo = new THREE.CylinderGeometry(0.15, 0.07, 0.48, 12);
  coreGeo.rotateX(Math.PI / 2);

  const leftRing = new THREE.Mesh(ringGeo, chassisDarkMat);
  leftRing.position.set(-0.3, -0.01, -1.07);
  body.add(leftRing);
  const rightRing = new THREE.Mesh(ringGeo, chassisDarkMat);
  rightRing.position.set(0.3, -0.01, -1.07);
  body.add(rightRing);

  const thrusterLeft = new THREE.Mesh(coreGeo, thrusterMat);
  thrusterLeft.position.set(-0.3, -0.01, -1.28);
  body.add(thrusterLeft);
  const thrusterRight = new THREE.Mesh(coreGeo, thrusterMat);
  thrusterRight.position.set(0.3, -0.01, -1.28);
  body.add(thrusterRight);

  // Twin rear stabilizer tail fins
  const finGeo = new THREE.BoxGeometry(0.07, 0.36, 0.46);
  const leftFin = new THREE.Mesh(finGeo, hullMat);
  leftFin.position.set(-0.44, 0.24, -0.84);
  leftFin.rotation.z = 0.25;
  body.add(leftFin);
  const rightFin = new THREE.Mesh(finGeo, hullMat);
  rightFin.position.set(0.44, 0.24, -0.84);
  rightFin.rotation.z = -0.25;
  body.add(rightFin);

  // Grounded soft contact shadow disc
  const shadowGeo = new THREE.PlaneGeometry(3.2, 3.6);
  shadowGeo.rotateX(-Math.PI / 2);
  const shadowMat = new THREE.MeshBasicMaterial({
    map: contactShadowTex,
    transparent: true,
    opacity: 0.72,
    depthWrite: false,
  });
  const shadowDisc = new THREE.Mesh(shadowGeo, shadowMat);
  shadowDisc.position.y = 0.03;
  group.add(shadowDisc);

  return {
    group,
    body,
    thrusterLeft,
    thrusterRight,
    hitFlashMat,
    hullMat,
    wingMat,
    shadowDisc,
  };
}

export interface SharedGeometries {
  orbCore: THREE.IcosahedronGeometry;
  orbRing: THREE.TorusGeometry;
  prismCore: THREE.CylinderGeometry;
  prismRing: THREE.TorusGeometry;
  diamondCore: THREE.OctahedronGeometry;
  diamondRing: THREE.TorusGeometry;
  nogoRing: THREE.TorusGeometry;
  nogoBar: THREE.BoxGeometry;
  obstacleBase: THREE.BoxGeometry;
  obstaclePillar: THREE.BoxGeometry;
  obstacleBeam: THREE.BoxGeometry;
  shadowPlane: THREE.PlaneGeometry;
}

export function createSharedGeometries(): SharedGeometries {
  const shadowPlane = new THREE.PlaneGeometry(2.1, 2.1);
  shadowPlane.rotateX(-Math.PI / 2);
  return {
    orbCore: new THREE.IcosahedronGeometry(0.56, 1),
    orbRing: new THREE.TorusGeometry(0.84, 0.075, 8, 24),
    prismCore: new THREE.CylinderGeometry(0.56, 0.56, 0.92, 6),
    prismRing: new THREE.TorusGeometry(0.82, 0.07, 6, 6),
    diamondCore: new THREE.OctahedronGeometry(0.7, 0),
    diamondRing: new THREE.TorusGeometry(0.86, 0.065, 8, 16),
    nogoRing: new THREE.TorusGeometry(0.78, 0.14, 8, 8),
    nogoBar: new THREE.BoxGeometry(1.38, 0.2, 0.2),
    obstacleBase: new THREE.BoxGeometry(1.9, 0.34, 0.72),
    obstaclePillar: new THREE.BoxGeometry(0.28, 1.45, 0.42),
    obstacleBeam: new THREE.BoxGeometry(1.88, 0.52, 0.32),
    shadowPlane,
  };
}

export function buildShapeStimulus(
  shape: StimulusShape,
  colorHex: string,
  emissiveHex: string,
  geos: SharedGeometries,
  contactShadowTex: THREE.CanvasTexture,
  isTarget: boolean
): THREE.Group {
  const group = new THREE.Group();

  const coreMat = new THREE.MeshStandardMaterial({
    color: new THREE.Color(colorHex),
    emissive: new THREE.Color(emissiveHex),
    emissiveIntensity: isTarget ? 1.15 : 0.65,
    roughness: 0.22,
    metalness: 0.35,
  });
  const ringMat = new THREE.MeshStandardMaterial({
    color: isTarget ? 0xf8fafc : new THREE.Color(colorHex),
    emissive: new THREE.Color(colorHex),
    emissiveIntensity: isTarget ? 0.6 : 0.3,
    roughness: 0.35,
    metalness: 0.55,
  });

  const visual = new THREE.Group();
  visual.position.y = 1.02;
  visual.name = 'spinner';

  if (shape === 'orb') {
    const core = new THREE.Mesh(geos.orbCore, coreMat);
    const ring = new THREE.Mesh(geos.orbRing, ringMat);
    ring.rotation.x = Math.PI * 0.35;
    visual.add(core, ring);
  } else if (shape === 'prism') {
    const core = new THREE.Mesh(geos.prismCore, coreMat);
    const ring = new THREE.Mesh(geos.prismRing, ringMat);
    ring.rotation.x = Math.PI / 2;
    visual.add(core, ring);
  } else {
    const core = new THREE.Mesh(geos.diamondCore, coreMat);
    core.scale.set(0.95, 1.25, 0.95);
    const ring = new THREE.Mesh(geos.diamondRing, ringMat);
    ring.rotation.y = Math.PI / 4;
    visual.add(core, ring);
  }

  group.add(visual);

  const shadowMat = new THREE.MeshBasicMaterial({
    map: contactShadowTex,
    transparent: true,
    opacity: 0.5,
    depthWrite: false,
  });
  const shadow = new THREE.Mesh(geos.shadowPlane, shadowMat);
  shadow.position.y = 0.025;
  group.add(shadow);

  return group;
}

export function buildNoGoStimulus(
  geos: SharedGeometries,
  contactShadowTex: THREE.CanvasTexture
): THREE.Group {
  const group = new THREE.Group();
  const visual = new THREE.Group();
  visual.position.y = 1.08;
  visual.name = 'spinner';

  const ringMat = new THREE.MeshStandardMaterial({
    color: 0xf43f5e,
    emissive: 0xbe123c,
    emissiveIntensity: 0.65,
    roughness: 0.3,
    metalness: 0.55,
  });
  const barMat = new THREE.MeshStandardMaterial({
    color: 0xf8fafc,
    emissive: 0x9f1239,
    emissiveIntensity: 0.25,
    roughness: 0.4,
    metalness: 0.2,
  });

  const ring = new THREE.Mesh(geos.nogoRing, ringMat);
  const barA = new THREE.Mesh(geos.nogoBar, barMat);
  barA.rotation.z = Math.PI / 4;
  const barB = new THREE.Mesh(geos.nogoBar, barMat);
  barB.rotation.z = -Math.PI / 4;
  visual.add(ring, barA, barB);
  group.add(visual);

  const shadowMat = new THREE.MeshBasicMaterial({
    map: contactShadowTex,
    transparent: true,
    opacity: 0.52,
    depthWrite: false,
  });
  const shadow = new THREE.Mesh(geos.shadowPlane, shadowMat);
  shadow.position.y = 0.025;
  group.add(shadow);

  return group;
}

export function buildObstacleModel(
  geos: SharedGeometries,
  hazardTex: THREE.CanvasTexture,
  contactShadowTex: THREE.CanvasTexture
): THREE.Group {
  const group = new THREE.Group();

  const baseMat = new THREE.MeshStandardMaterial({
    color: 0x1e293b,
    roughness: 0.78,
    metalness: 0.35,
  });
  const beamMat = new THREE.MeshStandardMaterial({
    map: hazardTex,
    color: 0xffffff,
    emissive: 0x7f1d1d,
    emissiveIntensity: 0.35,
    roughness: 0.42,
    metalness: 0.3,
  });
  const capMat = new THREE.MeshStandardMaterial({
    color: 0xf43f5e,
    emissive: 0xe11d48,
    emissiveIntensity: 0.85,
    roughness: 0.2,
    metalness: 0.5,
  });

  const base = new THREE.Mesh(geos.obstacleBase, baseMat);
  base.position.y = 0.17;
  base.castShadow = true;
  base.receiveShadow = true;

  const leftPillar = new THREE.Mesh(geos.obstaclePillar, baseMat);
  leftPillar.position.set(-0.74, 0.75, 0);
  leftPillar.castShadow = true;

  const rightPillar = new THREE.Mesh(geos.obstaclePillar, baseMat);
  rightPillar.position.set(0.74, 0.75, 0);
  rightPillar.castShadow = true;

  const beam = new THREE.Mesh(geos.obstacleBeam, beamMat);
  beam.position.set(0, 1.04, 0);
  beam.castShadow = true;

  const beaconLeft = new THREE.Mesh(new THREE.BoxGeometry(0.26, 0.12, 0.44), capMat);
  beaconLeft.position.set(-0.74, 1.54, 0);
  const beaconRight = new THREE.Mesh(new THREE.BoxGeometry(0.26, 0.12, 0.44), capMat);
  beaconRight.position.set(0.74, 1.54, 0);

  const shadowMat = new THREE.MeshBasicMaterial({
    map: contactShadowTex,
    transparent: true,
    opacity: 0.65,
    depthWrite: false,
  });
  const shadow = new THREE.Mesh(geos.shadowPlane, shadowMat);
  shadow.scale.set(1.25, 0.85, 1);
  shadow.position.y = 0.025;

  group.add(base, leftPillar, rightPillar, beam, beaconLeft, beaconRight, shadow);
  return group;
}
