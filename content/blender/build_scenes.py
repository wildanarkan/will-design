"""
Builds the demo interiors for Will Design from CC0 Poly Haven assets (https://polyhaven.com, CC0 1.0).

Run headless:
  blender -b --factory-startup --python content/blender/build_scenes.py -- <out_dir> [scene_id ...]

For every scene it writes into <out_dir>:
  <id>.glb          the model the app downloads
  <id>_hero.jpg     catalog / detail photo, rendered from the same scene
  <id>.json         furniture hotspots (glTF coordinates) and asset credits
"""
import bpy
import bmesh
import json
import math
import os
import sys
import urllib.request
from mathutils import Vector

HERE = os.path.dirname(os.path.abspath(__file__))
CACHE = os.path.join(HERE, "..", "cache")
API = "https://api.polyhaven.com"
UA = {"User-Agent": "WillDesignContentBuilder/1.0"}


# ----------------------------------------------------------------------------- downloads

def _get(url, dest=None):
    req = urllib.request.Request(url, headers=UA)
    with urllib.request.urlopen(req, timeout=120) as r:
        data = r.read()
    if dest:
        os.makedirs(os.path.dirname(dest), exist_ok=True)
        with open(dest, "wb") as f:
            f.write(data)
    return data


def fetch(url, dest):
    if not os.path.exists(dest):
        print("  download", url)
        _get(url, dest)
    return dest


_files_cache = {}


def files(asset_id):
    if asset_id not in _files_cache:
        p = os.path.join(CACHE, "api", asset_id + ".json")
        if not os.path.exists(p):
            _get(f"{API}/files/{asset_id}", p)
        with open(p, "r", encoding="utf-8") as f:
            _files_cache[asset_id] = json.load(f)
    return _files_cache[asset_id]


def model_path(asset_id, res):
    entry = files(asset_id)["gltf"][res]["gltf"]
    base = os.path.join(CACHE, "models", asset_id, res)
    main = fetch(entry["url"], os.path.join(base, os.path.basename(entry["url"])))
    for rel, inc in entry.get("include", {}).items():
        fetch(inc["url"], os.path.join(base, rel))
    return main


def texture_maps(tex_id, res):
    f = files(tex_id)
    base = os.path.join(CACHE, "textures", tex_id, res)
    out = {}
    for key, name in (("Diffuse", "diff"), ("nor_gl", "nor"), ("Rough", "rough")):
        if key in f and res in f[key]:
            url = f[key][res]["jpg"]["url"]
            out[name] = fetch(url, os.path.join(base, os.path.basename(url)))
    return out


def thumbnail(asset_id, dest):
    return fetch(f"https://cdn.polyhaven.com/asset_img/thumbs/{asset_id}.png?width=256&height=256", dest)


# ----------------------------------------------------------------------------- scene helpers

def reset_scene():
    bpy.ops.wm.read_factory_settings(use_empty=True)


def pbr_material(name, tex_id, res, tint=None, roughness_scale=1.0):
    maps = texture_maps(tex_id, res)
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    mat.use_backface_culling = True  # exported as doubleSided=false → walls vanish when seen from outside
    nt = mat.node_tree
    bsdf = nt.nodes.get("Principled BSDF")
    if "diff" in maps:
        img = nt.nodes.new("ShaderNodeTexImage")
        img.image = bpy.data.images.load(maps["diff"])
        if tint:
            mix = nt.nodes.new("ShaderNodeMix")
            mix.data_type = "RGBA"
            mix.blend_type = "MULTIPLY"
            mix.inputs[0].default_value = 1.0
            nt.links.new(img.outputs["Color"], mix.inputs[6])
            mix.inputs[7].default_value = (*tint, 1.0)
            nt.links.new(mix.outputs[2], bsdf.inputs["Base Color"])
        else:
            nt.links.new(img.outputs["Color"], bsdf.inputs["Base Color"])
    if "rough" in maps:
        img = nt.nodes.new("ShaderNodeTexImage")
        img.image = bpy.data.images.load(maps["rough"])
        img.image.colorspace_settings.name = "Non-Color"
        nt.links.new(img.outputs["Color"], bsdf.inputs["Roughness"])
    if "nor" in maps:
        img = nt.nodes.new("ShaderNodeTexImage")
        img.image = bpy.data.images.load(maps["nor"])
        img.image.colorspace_settings.name = "Non-Color"
        nm = nt.nodes.new("ShaderNodeNormalMap")
        nt.links.new(img.outputs["Color"], nm.inputs["Color"])
        nt.links.new(nm.outputs["Normal"], bsdf.inputs["Normal"])
    return mat


def flat_material(name, rgb, roughness=0.6, metallic=0.0):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    mat.use_backface_culling = True
    bsdf = mat.node_tree.nodes.get("Principled BSDF")
    bsdf.inputs["Base Color"].default_value = (*rgb, 1.0)
    bsdf.inputs["Roughness"].default_value = roughness
    bsdf.inputs["Metallic"].default_value = metallic
    return mat


def quad(name, v0, v1, v2, v3, mat, tile):
    """Single-sided quad; vertices counter-clockwise as seen from the visible side. UVs in world units / tile."""
    mesh = bpy.data.meshes.new(name)
    obj = bpy.data.objects.new(name, mesh)
    bpy.context.collection.objects.link(obj)
    bm = bmesh.new()
    vs = [bm.verts.new(v) for v in (v0, v1, v2, v3)]
    face = bm.faces.new(vs)
    uv = bm.loops.layers.uv.new("UVMap")
    o = Vector(v0)
    e1 = (Vector(v1) - o).normalized()
    e2 = (Vector(v3) - o).normalized()
    for loop in face.loops:
        d = loop.vert.co - o
        loop[uv].uv = (d.dot(e1) / tile, d.dot(e2) / tile)
    bm.to_mesh(mesh)
    bm.free()
    mesh.materials.append(mat)
    return obj


def box(name, size, location, mat, rot_z=0.0):
    bpy.ops.mesh.primitive_cube_add(size=1, location=location, rotation=(0, 0, math.radians(rot_z)))
    o = bpy.context.active_object
    o.name = name
    o.scale = size
    bpy.ops.object.transform_apply(location=False, rotation=False, scale=True)
    o.data.materials.append(mat)
    return o


def rounded_box(name, size, location, mat, bevel=0.04, rot_z=0.0):
    o = box(name, size, location, mat, rot_z)
    mod = o.modifiers.new("bevel", "BEVEL")
    mod.width = bevel
    mod.segments = 4
    bpy.context.view_layer.objects.active = o
    bpy.ops.object.modifier_apply(modifier=mod.name)
    bpy.ops.object.shade_smooth()
    return o


def room(width, depth, height, floor_mat, wall_mats, floor_tile=2.0, wall_tile=2.0):
    """Open-top room centred at the origin. wall_mats = (back, front, left, right)."""
    w, d, h = width / 2, depth / 2, height
    quad("Floor", (-w, -d, 0), (w, -d, 0), (w, d, 0), (-w, d, 0), floor_mat, floor_tile)
    quad("Wall_Back", (-w, d, 0), (w, d, 0), (w, d, h), (-w, d, h), wall_mats[0], wall_tile)
    quad("Wall_Front", (w, -d, 0), (-w, -d, 0), (-w, -d, h), (w, -d, h), wall_mats[1], wall_tile)
    quad("Wall_Left", (-w, -d, 0), (-w, d, 0), (-w, d, h), (-w, -d, h), wall_mats[2], wall_tile)
    quad("Wall_Right", (w, d, 0), (w, -d, 0), (w, -d, h), (w, d, h), wall_mats[3], wall_tile)


def _bounds(objs):
    lo = Vector((1e9, 1e9, 1e9))
    hi = Vector((-1e9, -1e9, -1e9))
    for o in objs:
        if o.type != "MESH":
            continue
        for c in o.bound_box:
            p = o.matrix_world @ Vector(c)
            lo = Vector(map(min, lo, p))
            hi = Vector(map(max, hi, p))
    return lo, hi


def place(asset_id, res, location, rot_z=0.0, scale=1.0, label=None, hang=False):
    """
    Imports a Poly Haven glTF model under an empty and returns (empty, hotspot point in Blender coords).
    hang=True puts the model's top at location.z (pendants), otherwise its origin sits at location.
    """
    before = set(bpy.data.objects)
    bpy.ops.import_scene.gltf(filepath=model_path(asset_id, res))
    new = [o for o in bpy.data.objects if o not in before]
    root = bpy.data.objects.new(label or asset_id, None)
    bpy.context.collection.objects.link(root)
    for o in new:
        if o.parent is None:
            o.parent = root
    root.location = location
    root.rotation_euler = (0, 0, math.radians(rot_z))
    root.scale = (scale, scale, scale)
    bpy.context.view_layer.update()
    lo, hi = _bounds(new)
    if hang:
        root.location.z -= hi.z - location[2]
        bpy.context.view_layer.update()
        lo, hi = _bounds(new)
        hotspot = Vector(((lo.x + hi.x) / 2, (lo.y + hi.y) / 2, lo.z - 0.08))
    else:
        hotspot = Vector(((lo.x + hi.x) / 2, (lo.y + hi.y) / 2, hi.z + 0.08))
    print(f"  placed {label or asset_id}: lo={tuple(round(v, 2) for v in lo)} hi={tuple(round(v, 2) for v in hi)}")
    return root, hotspot


def dedupe_images_and_materials():
    """Re-imported models create duplicate image/material datablocks; merge them so each texture ships (and uploads) once."""
    by_path = {}
    for img in list(bpy.data.images):
        key = os.path.normcase(bpy.path.abspath(img.filepath)) if img.filepath else None
        if not key:
            continue
        if key in by_path:
            img.user_remap(by_path[key])
            bpy.data.images.remove(img)
        else:
            by_path[key] = img
    by_name = {}
    for mat in list(bpy.data.materials):
        base = mat.name.split(".")[0]
        if base in by_name and mat.name != base:
            mat.user_remap(by_name[base])
            bpy.data.materials.remove(mat)
        else:
            by_name.setdefault(base, mat)


def to_gltf(v):
    """Blender Z-up → glTF Y-up."""
    return [round(v.x, 4), round(v.z, 4), round(-v.y, 4)]


def setup_world(hdri_path, strength=1.0):
    world = bpy.data.worlds.new("World")
    bpy.context.scene.world = world
    world.use_nodes = True
    nt = world.node_tree
    env = nt.nodes.new("ShaderNodeTexEnvironment")
    env.image = bpy.data.images.load(hdri_path)
    bg = nt.nodes.get("Background")
    bg.inputs["Strength"].default_value = strength
    nt.links.new(env.outputs["Color"], bg.inputs["Color"])


def add_light(kind, location, energy, color=(1, 0.95, 0.88), size=0.3, rotation=(0, 0, 0)):
    data = bpy.data.lights.new(f"{kind}_light", kind)
    data.energy = energy
    data.color = color
    if kind in ("POINT", "SPOT"):
        data.shadow_soft_size = size
    obj = bpy.data.objects.new(data.name, data)
    obj.location = location
    obj.rotation_euler = rotation
    bpy.context.collection.objects.link(obj)
    return obj


def render_hero(path, cam_loc, look_at, lens=20):
    scene = bpy.context.scene
    cam_data = bpy.data.cameras.new("HeroCam")
    cam_data.lens = lens
    cam = bpy.data.objects.new("HeroCam", cam_data)
    bpy.context.collection.objects.link(cam)
    cam.location = cam_loc
    direction = Vector(look_at) - Vector(cam_loc)
    cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
    scene.camera = cam
    for engine in ("BLENDER_EEVEE", "BLENDER_EEVEE_NEXT"):
        try:
            scene.render.engine = engine
            break
        except TypeError:
            continue
    scene.render.resolution_x = 1280
    scene.render.resolution_y = 720
    scene.render.image_settings.file_format = "JPEG"
    scene.render.image_settings.quality = 88
    try:
        scene.view_settings.view_transform = "AgX"
        scene.view_settings.look = "AgX - Medium High Contrast"
    except TypeError:
        pass
    scene.render.filepath = path
    bpy.ops.render.render(write_still=True)
    # The hero camera and lights are not part of the exported model.
    bpy.data.objects.remove(cam, do_unlink=True)


SMALL_PROPS = ("alarm_clock", "ceramic_vase", "book_encyclopedia", "hanging_picture_frame", "desk_lamp",
               "modern_ceiling_lamp", "hanging_industrial_lamp", "side_table", "throw_pillows")


def export_glb(path, lossless_textures=False):
    for o in list(bpy.data.objects):
        if o.type in ("LIGHT", "CAMERA"):
            bpy.data.objects.remove(o, do_unlink=True)
    dedupe_images_and_materials()
    # Low-end GPU budget: small props don't need 1K maps.
    for img in bpy.data.images:
        if img.source == "FILE" and any(p in img.name for p in SMALL_PROPS) and img.size[0] > 512:
            img.scale(512, 512)
    if lossless_textures:
        # Production-style asset: lossless PNG textures. The exporter keeps each image's source format,
        # so every texture is re-encoded to a PNG file first (large file, same GPU footprint once decoded).
        png_dir = os.path.join(CACHE, "png", os.path.splitext(os.path.basename(path))[0])
        os.makedirs(png_dir, exist_ok=True)
        for img in bpy.data.images:
            if img.source != "FILE" or not img.filepath:
                continue
            _ = img.pixels[0]  # force load
            target = os.path.join(png_dir, os.path.splitext(bpy.path.basename(img.filepath))[0] + ".png")
            img.file_format = "PNG"
            img.save(filepath=target)
            img.filepath = target
            img.reload()
    bpy.ops.export_scene.gltf(
        filepath=path,
        export_format="GLB",
        export_yup=True,
        export_apply=True,
        export_lights=False,
        export_cameras=False,
        export_image_format="AUTO",
        export_texcoords=True,
        export_normals=True,
        export_tangents=False,
        export_animations=False,
    )


# ----------------------------------------------------------------------------- scenes

def scene_industrial_loft(res):
    floor = pbr_material("Floor", "plank_flooring_02", res)
    brick = pbr_material("Brick", "red_brick_03", res)
    plaster = pbr_material("Plaster", "grey_plaster_02", res)
    room(6.0, 5.0, 3.0, floor, (brick, plaster, plaster, brick), floor_tile=2.5, wall_tile=2.0)
    rug = flat_material("Rug", (0.42, 0.36, 0.32), roughness=0.95)
    box("Rug", (2.8, 2.0, 0.012), (0.2, 0.3, 0.006), rug)
    items = []

    def add(asset, loc, rot, name, desc, scale=1.0, hang=False):
        _, top = place(asset, res, loc, rot, scale, name, hang)
        items.append({"asset": asset, "name": name, "description": desc, "top": top})

    add("sofa_03", (0.2, 1.75, 0), 0, "Sofa", "Deep three-seat sofa in worn leather with a solid timber base.")
    add("industrial_coffee_table", (0.2, 0.3, 0), 0, "Coffee Table", "Reclaimed-wood top on a riveted steel frame.")
    add("ArmChair_01", (-1.9, 0.2, 0), 90, "Armchair", "Upholstered lounge armchair facing the sofa.")
    add("steel_frame_shelves_02", (2.6, 1.0, 0), -90, "Shelving", "Open steel-frame shelving for books and display pieces.")
    add("potted_plant_02", (-2.4, 2.0, 0), 0, "Plant", "Large potted plant to soften the brick and steel.")
    add("hanging_industrial_lamp", (0.2, 0.3, 3.0), 0, "Pendant Lamp", "Caged industrial pendant above the coffee table.", hang=True)
    add("side_table_01", (-1.25, 1.8, 0), 0, "Side Table", "Small round side table next to the sofa.")

    add_light("POINT", (0.2, 0.3, 2.3), 120)
    add_light("SUN", (0, 0, 6), 3.0, rotation=(math.radians(35), 0, math.radians(30)))
    return items, ((-2.6, -2.2, 1.55), (0.6, 1.2, 0.7))


def scene_modern_bedroom(res):
    floor = pbr_material("Floor", "laminate_floor_02", res)
    plaster = flat_material("Paint", (0.84, 0.82, 0.79), roughness=0.85)
    accent = pbr_material("Accent", "painted_plaster_wall", res, tint=(0.78, 0.72, 0.66))
    room(5.0, 4.6, 2.9, floor, (accent, plaster, plaster, plaster), floor_tile=2.0, wall_tile=2.5)
    frame_mat = pbr_material("BedWood", "wood_cabinet_worn_long", res)
    linen = flat_material("Linen", (0.86, 0.84, 0.8), roughness=0.9)
    throw = flat_material("Throw", (0.42, 0.35, 0.31), roughness=0.95)
    head = flat_material("Headboard", (0.62, 0.56, 0.52), roughness=0.85)
    # Platform bed modelled in-scene (no CC0 contemporary bed exists on Poly Haven).
    box("BedFrame", (1.7, 2.15, 0.28), (0, 1.12, 0.14), frame_mat)
    rounded_box("Mattress", (1.6, 2.0, 0.24), (0, 1.12, 0.40), linen, bevel=0.06)
    rounded_box("Throw", (1.64, 0.7, 0.05), (0, 0.45, 0.53), throw, bevel=0.02)
    rounded_box("Headboard", (1.8, 0.1, 1.0), (0, 2.25, 0.62), head, bevel=0.04)
    rug = flat_material("Rug", (0.8, 0.77, 0.72), roughness=0.95)
    box("Rug", (2.4, 1.6, 0.012), (0, 0.2, 0.006), rug)
    items = [{"asset": None, "name": "Bed", "description": "Low platform bed in worn oak with an upholstered headboard.",
              "top": Vector((0, 1.0, 0.75))}]

    def add(asset, loc, rot, name, desc, scale=1.0, hang=False):
        _, top = place(asset, res, loc, rot, scale, name, hang)
        items.append({"asset": asset, "name": name, "description": desc, "top": top})

    add("throw_pillows_01", (0, 1.95, 0.52), 0, "Cushions", "Layered throw pillows in soft neutral tones.")
    add("painted_wooden_nightstand", (-1.25, 2.0, 0), 0, "Nightstand", "Painted wooden nightstand with a drawer.")
    add("painted_wooden_nightstand", (1.25, 2.0, 0), 0, "Nightstand Right", "Matching nightstand on the right.")
    add("potted_plant_01", (2.0, -1.6, 0), 0, "Plant", "Tall indoor plant in a ceramic pot.")
    add("modern_arm_chair_01", (-1.75, -1.2, 0), 135, "Reading Chair", "Modern armchair for a reading corner.")
    add("wooden_display_shelves_01", (2.3, 0.6, 0), -90, "Display Shelves", "Slim wooden display shelves.")

    add_light("POINT", (0, 0.5, 2.5), 90)
    add_light("SUN", (0, 0, 6), 2.5, rotation=(math.radians(40), 0, math.radians(-25)))
    return items, ((1.95, -2.05, 1.55), (-0.35, 1.2, 0.45))


def scene_workspace(res):
    # Large surfaces get 2K maps in this production-sized scene.
    floor = pbr_material("Floor", "herringbone_parquet", "2k")
    plaster = flat_material("Paint", (0.86, 0.85, 0.83), roughness=0.85)
    concrete = pbr_material("Concrete", "concrete_panels", "2k")
    room(6.4, 5.2, 3.0, floor, (concrete, plaster, plaster, plaster), floor_tile=2.0, wall_tile=2.5)
    items = []

    def add(asset, loc, rot, name, desc, scale=1.0, hotspot=True, hang=False):
        _, top = place(asset, res, loc, rot, scale, name, hang)
        if hotspot:
            items.append({"asset": asset, "name": name, "description": desc, "top": top})

    add("metal_office_desk", (-1.0, 1.9, 0), 180, "Desk", "Powder-coated steel desk with a generous work surface.")
    add("metal_office_desk", (1.2, 1.9, 0), 180, "Desk 2", "Second workstation for a shared studio.", hotspot=False)
    add("SchoolChair_01", (-1.0, 1.25, 0), 190, "Chair", "Bent-ply task chair.")
    add("SchoolChair_01", (1.2, 1.25, 0), 168, "Chair 2", "", hotspot=False)
    add("desk_lamp_arm_01", (-1.5, 2.15, 0.76), 200, "Desk Lamp", "Articulated task lamp for focused lighting.")
    add("steel_frame_shelves_02", (2.9, 0.2, 0), -90, "Cabinet", "Open steel shelving used as a storage cabinet.")
    add("book_encyclopedia_set_01", (-2.95, 0.7, 1.88), 90, "Books", "Reference books on the middle shelf.", hotspot=False)
    add("mid_century_lounge_chair", (-2.2, -1.3, 0), 135, "Lounge Chair", "Mid-century lounge chair for breaks.")
    add("coffee_table_round_01", (-1.3, -1.6, 0), 0, "Round Table", "Low round coffee table.")
    add("potted_plant_01", (2.7, -2.1, 0), 0, "Plant", "Tall potted plant in the corner.")
    add("potted_plant_04", (1.75, 2.15, 0.79), 0, "Desk Plant", "", hotspot=False)
    add("potted_plant_02", (-2.8, 2.2, 0), 0, "Plant 2", "", hotspot=False)
    add("modern_ceiling_lamp_01", (0.1, 1.6, 3.0), 0, "Ceiling Lamp", "Modern pendant above the desks.", hang=True)
    add("hanging_picture_frame_02", (0.1, 2.58, 1.7), 0, "Artwork", "Framed print on the concrete wall.")
    add("metal_office_desk", (-1.0, -0.4, 0), 0, "Desk 3", "", hotspot=False)
    add("SchoolChair_01", (-1.0, 0.3, 0), 0, "Chair 3", "", hotspot=False)
    add("drawer_cabinet", (-2.95, 0.7, 0), 90, "Drawer Cabinet", "Wooden drawer cabinet for documents.")
    add("wooden_bookshelf_worn", (-2.95, -0.4, 0), 90, "Bookshelf", "Worn timber bookshelf.", hotspot=False)
    add("alarm_clock_01", (1.4, 2.1, 0.76), 160, "Clock", "", hotspot=False)
    add("ceramic_vase_02", (-0.6, 2.2, 0.76), 0, "Vase", "", hotspot=False)

    add_light("POINT", (0.1, 1.6, 2.4), 140)
    add_light("SUN", (0, 0, 6), 3.0, rotation=(math.radians(30), 0, math.radians(15)))
    return items, ((2.85, -2.35, 1.7), (-0.9, 1.5, 0.6))


SCENES = {
    # id: (builder, texture/model resolution)
    "industrial-loft-living": (scene_industrial_loft, "1k"),
    "modern-bed-room": (scene_modern_bedroom, "1k"),
    # The large scene (~100 MB) exercises the big-file download/cache path; textures stay 1K for low-end GPUs.
    "focus-workspace": (scene_workspace, "1k"),
}

# Scenes exported with PNG textures to produce a realistic ~100 MB production file.
LOSSLESS = {"focus-workspace": True}


def build(scene_id, out_dir):
    builder, res = SCENES[scene_id]
    print(f"== {scene_id} ({res})")
    reset_scene()
    hdri = fetch("https://dl.polyhaven.org/file/ph-assets/HDRIs/hdr/1k/lythwood_room_1k.hdr",
                 os.path.join(CACHE, "hdri", "lythwood_room_1k.hdr"))
    setup_world(hdri, 0.8)
    items, (cam, target) = builder(res)
    render_hero(os.path.join(out_dir, f"{scene_id}_hero.jpg"), cam, target)

    thumbs_dir = os.path.join(out_dir, "thumbs")
    credits = sorted({i["asset"] for i in items if i["asset"]})
    meta = {"id": scene_id, "resolution": res, "furniture": [], "credits": credits}
    for i in items:
        thumb = None
        if i["asset"]:
            thumb = f"{i['asset']}.png"
            thumbnail(i["asset"], os.path.join(thumbs_dir, thumb))
        meta["furniture"].append({
            "name": i["name"],
            "description": i["description"],
            "asset": i["asset"],
            "thumbnail": thumb,
            "position": to_gltf(i["top"]),
        })
    export_glb(os.path.join(out_dir, f"{scene_id}.glb"), lossless_textures=LOSSLESS.get(scene_id, False))
    with open(os.path.join(out_dir, f"{scene_id}.json"), "w", encoding="utf-8") as f:
        json.dump(meta, f, indent=2)


def main():
    argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    out_dir = os.path.abspath(argv[0] if argv else os.path.join(HERE, "..", "build"))
    os.makedirs(out_dir, exist_ok=True)
    ids = argv[1:] or list(SCENES)
    for sid in ids:
        build(sid, out_dir)


main()
