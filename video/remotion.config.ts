import {Config} from '@remotion/cli/config';

Config.setVideoImageFormat('jpeg');
Config.setJpegQuality(95);
Config.setCodec('h264');
Config.setCrf(18);
Config.setPixelFormat('yuv420p');
// WebGL is required for the 3D showcase. "angle" uses the GPU; on machines
// without one, override with --gl=swangle (software, slower).
Config.setChromiumOpenGlRenderer('angle');
Config.setOverwriteOutput(true);
