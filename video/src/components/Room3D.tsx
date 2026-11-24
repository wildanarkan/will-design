import {Environment, useGLTF} from '@react-three/drei';
import {useThree} from '@react-three/fiber';
import {ThreeCanvas} from '@remotion/three';
import React, {useLayoutEffect, useMemo} from 'react';
import {staticFile} from 'remotion';
import * as THREE from 'three';

export type Orbit = {
  /** Horizontal angle around the room, radians. */
  yaw: number;
  /** Elevation, radians (negative looks down). */
  pitch: number;
  /** Multiplier on the fitted distance (<1 = closer). */
  zoom: number;
  /** Vertical framing offset, in room radii. */
  lift?: number;
};

const FOV = 32;

const Room: React.FC<{url: string; orbit: Orbit; aspect: number}> = ({url, orbit, aspect}) => {
  const {scene} = useGLTF(url);
  const camera = useThree((s) => s.camera) as THREE.PerspectiveCamera;

  const {center, radius} = useMemo(() => {
    scene.traverse((o) => {
      const m = o as THREE.Mesh;
      if (m.isMesh) {
        m.frustumCulled = false;
        const mats = Array.isArray(m.material) ? m.material : [m.material];
        // Back-face culling turns the closed room into a dollhouse, like the app's Filament viewer.
        mats.forEach((mat) => (mat.side = THREE.FrontSide));
      }
    });
    const box = new THREE.Box3().setFromObject(scene);
    const sphere = box.getBoundingSphere(new THREE.Sphere());
    return {center: sphere.center, radius: sphere.radius};
  }, [scene]);

  useLayoutEffect(() => {
    const vfov = (FOV * Math.PI) / 180;
    const hfov = 2 * Math.atan(Math.tan(vfov / 2) * aspect);
    const fit = radius / Math.sin(Math.min(vfov, hfov) / 2);
    const d = fit * orbit.zoom;
    const cp = Math.cos(orbit.pitch);
    const target = center.clone().add(new THREE.Vector3(0, (orbit.lift ?? 0) * radius, 0));
    camera.fov = FOV;
    camera.near = 0.05;
    camera.far = 200;
    camera.position.set(
      target.x + d * cp * Math.sin(orbit.yaw),
      target.y - d * Math.sin(orbit.pitch),
      target.z + d * cp * Math.cos(orbit.yaw),
    );
    camera.lookAt(target);
    camera.updateProjectionMatrix();
  }, [camera, center, radius, orbit.yaw, orbit.pitch, orbit.zoom, orbit.lift, aspect]);

  return <primitive object={scene} />;
};

/** A real GLB from the catalog rendered with three.js, driven by the Remotion frame. */
export const Room3D: React.FC<{model: string; orbit: Orbit; width: number; height: number}> = ({
  model,
  orbit,
  width,
  height,
}) => (
  <ThreeCanvas
    width={width}
    height={height}
    gl={{preserveDrawingBuffer: true, antialias: true, alpha: true}}
    dpr={1}
    camera={{fov: FOV, position: [0, 3, 8]}}
    onCreated={({gl}) => {
      gl.toneMapping = THREE.ACESFilmicToneMapping;
      gl.toneMappingExposure = 1.05;
      gl.outputColorSpace = THREE.SRGBColorSpace;
    }}
  >
    <Environment files={staticFile('env/environment.hdr')} environmentIntensity={0.9} />
    <ambientLight intensity={0.35} color="#fff4ea" />
    <directionalLight position={[4, 8, 5]} intensity={1.6} color="#fff1e0" />
    <Room url={staticFile(model)} orbit={orbit} aspect={width / height} />
  </ThreeCanvas>
);
