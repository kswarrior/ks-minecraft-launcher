use image::imageops::FilterType;
use image::RgbaImage;
use std::f32::consts::PI;
use std::path::Path;

const YAW_COUNT: usize = 12;
const WALK_FRAMES: usize = 10;
const HI_FRAMES: usize = 8;
const CLAP_FRAMES: usize = 8;
const RUN_FRAMES: usize = 8;
const ROWS: usize = WALK_FRAMES + HI_FRAMES + CLAP_FRAMES + RUN_FRAMES;
// Pack the 34 frame rows into two 17-row blocks side by side so the atlas
// stays under 4096px in both dimensions (2880x3128) for mobile GPUs.
const ATLAS_BLOCK_ROWS: usize = ROWS / 2;
const FW: usize = 120;
const FH: usize = 184;
const SCALE: f32 = 4.7;
const OX: f32 = 60.0;
const OY: f32 = 176.0;
const PITCH: f32 = 7.0 * PI / 180.0;

#[derive(Clone, Copy)]
enum Part {
    Head,
    Body,
    RightArm,
    LeftArm,
    RightLeg,
    LeftLeg,
}

struct BoxDef {
    part: Part,
    bounds: [f32; 6],
    base_tex: [i32; 12],
    overlay_tex: [i32; 12],
}

#[derive(Clone, Copy, Default)]
struct Pose {
    right_arm_x: f32,
    left_arm_x: f32,
    right_leg_x: f32,
    left_leg_x: f32,
    right_arm_z: f32,
    left_arm_z: f32,
    body_bob: f32,
}

struct Face {
    quad: [[f32; 2]; 4],
    depth: f32,
    tx: i32,
    ty: i32,
    tw: i32,
    th: i32,
    shade: f32,
}

pub fn render_sheet(skin_path: &Path, sheet_path: &Path) -> Result<(), String> {
    let decoded = image::open(skin_path).map_err(|e| format!("Could not read skin image: {e}"))?;
    let mut rgba = decoded.to_rgba8();
    if rgba.dimensions() == (128, 128) {
        rgba = image::imageops::resize(&rgba, 64, 64, FilterType::Nearest);
    }
    if rgba.dimensions() != (64, 64) {
        return Err("Skin must be a 64x64 PNG image".to_string());
    }
    let skin = rgba.into_raw();
    let boxes = build_boxes();
    let width = (YAW_COUNT * 2) * FW;
    let height = ATLAS_BLOCK_ROWS * FH;
    let mut buffer = vec![0u8; width * height * 4];

    for row in 0..ROWS {
        let pose = pose_for(row);
        let block = row / ATLAS_BLOCK_ROWS;
        let atlas_row = row % ATLAS_BLOCK_ROWS;
        for col in 0..YAW_COUNT {
            let yaw = 2.0 * PI * col as f32 / YAW_COUNT as f32;
            draw_frame(
                &mut buffer,
                width,
                (block * YAW_COUNT + col) * FW,
                atlas_row * FH,
                &skin,
                &boxes,
                &pose,
                yaw,
            );
        }
    }

    if let Some(parent) = sheet_path.parent() {
        std::fs::create_dir_all(parent).map_err(|e| format!("Could not create skin folder: {e}"))?;
    }
    // Save a small first-frame preview used by the skin picker. This keeps
    // opening the picker fast instead of decoding the full sprite sheet.
    if let Some(parent) = sheet_path.parent() {
        let preview_path = parent.join("custom_preview.png");
        let mut preview_buf = vec![0u8; FW * FH * 4];
        for y in 0..FH {
            let src = y * width * 4;
            let dst = y * FW * 4;
            preview_buf[dst..dst + FW * 4].copy_from_slice(&buffer[src..src + FW * 4]);
        }
        if let Some(preview) = RgbaImage::from_raw(FW as u32, FH as u32, preview_buf) {
            let _ = preview.save(&preview_path);
        }
    }

    let image = RgbaImage::from_raw(width as u32, height as u32, buffer)
        .ok_or_else(|| "Could not build custom skin sheet".to_string())?;
    image
        .save(sheet_path)
        .map_err(|e| format!("Could not save custom skin sheet: {e}"))?;
    Ok(())
}

fn build_boxes() -> Vec<BoxDef> {
    vec![
        BoxDef {
            part: Part::Head,
            bounds: [-4.0, 4.0, 24.0, 32.0, -4.0, 4.0],
            base_tex: [8, 0, 16, 0, 0, 8, 8, 8, 16, 8, 24, 8],
            overlay_tex: [32, 0, 40, 0, 32, 8, 40, 8, 48, 8, 56, 8],
        },
        BoxDef {
            part: Part::Body,
            bounds: [-4.0, 4.0, 12.0, 24.0, -2.0, 2.0],
            base_tex: [20, 16, 28, 16, 16, 20, 20, 20, 28, 20, 32, 20],
            overlay_tex: [20, 32, 28, 32, 16, 36, 20, 36, 28, 36, 32, 36],
        },
        BoxDef {
            part: Part::RightArm,
            bounds: [-8.0, -4.0, 12.0, 24.0, -2.0, 2.0],
            base_tex: [44, 16, 48, 16, 40, 20, 44, 20, 48, 20, 52, 20],
            overlay_tex: [44, 32, 48, 32, 40, 36, 44, 36, 48, 36, 52, 36],
        },
        BoxDef {
            part: Part::LeftArm,
            bounds: [4.0, 8.0, 12.0, 24.0, -2.0, 2.0],
            base_tex: [36, 48, 40, 48, 32, 52, 36, 52, 40, 52, 44, 52],
            overlay_tex: [52, 48, 56, 48, 48, 52, 52, 52, 56, 52, 60, 52],
        },
        BoxDef {
            part: Part::RightLeg,
            bounds: [-4.0, 0.0, 0.0, 12.0, -2.0, 2.0],
            base_tex: [4, 16, 8, 16, 0, 20, 4, 20, 8, 20, 12, 20],
            overlay_tex: [4, 32, 8, 32, 0, 36, 4, 36, 8, 36, 12, 36],
        },
        BoxDef {
            part: Part::LeftLeg,
            bounds: [0.0, 4.0, 0.0, 12.0, -2.0, 2.0],
            base_tex: [20, 48, 24, 48, 16, 52, 20, 52, 24, 52, 28, 52],
            overlay_tex: [4, 48, 8, 48, 0, 52, 4, 52, 8, 52, 12, 52],
        },
    ]
}

fn pose_for(row: usize) -> Pose {
    let mut p = Pose::default();
    if row < WALK_FRAMES {
        let phase = 2.0 * PI * row as f32 / WALK_FRAMES as f32;
        let s = phase.sin();
        p.right_leg_x = 0.62 * s;
        p.left_leg_x = -0.62 * s;
        p.right_arm_x = -0.50 * s;
        p.left_arm_x = 0.50 * s;
        p.body_bob = 0.32 * phase.sin().abs() - 0.16;
    } else if row < WALK_FRAMES + HI_FRAMES {
        let f = row - WALK_FRAMES;
        let phase = 2.0 * PI * f as f32 / 4.0;
        p.right_arm_z = -2.35 + 0.32 * phase.sin();
        p.right_arm_x = -0.12;
        p.left_arm_x = 0.08 * phase.sin();
        p.left_arm_z = 0.06;
        p.body_bob = 0.15 * phase.sin() - 0.05;
        p.right_leg_x = -0.06;
        p.left_leg_x = 0.06;
    } else if row < WALK_FRAMES + HI_FRAMES + CLAP_FRAMES {
        let f = row - WALK_FRAMES - HI_FRAMES;
        let phase = 2.0 * PI * f as f32 / CLAP_FRAMES as f32;
        let open = 0.5 * (1.0 + phase.cos());
        p.right_arm_x = -0.95;
        p.left_arm_x = -0.95;
        p.right_arm_z = 0.57 - 0.38 * open;
        p.left_arm_z = -(0.57 - 0.38 * open);
        p.body_bob = 0.10 * phase.sin() - 0.04;
        p.right_leg_x = 0.04;
        p.left_leg_x = -0.04;
    } else {
        let f = row - WALK_FRAMES - HI_FRAMES - CLAP_FRAMES;
        let phase = 2.0 * PI * f as f32 / RUN_FRAMES as f32;
        let s = phase.sin();
        p.right_leg_x = 0.98 * s;
        p.left_leg_x = -0.98 * s;
        p.right_arm_x = -0.86 * s;
        p.left_arm_x = 0.86 * s;
        p.body_bob = 0.50 * phase.sin().abs() - 0.25;
    }
    p
}

fn transform_point(part: Part, mut x: f32, mut y: f32, mut z: f32, p: &Pose) -> [f32; 3] {
    y += p.body_bob;
    match part {
        Part::RightArm => {
            let (px, py, pz) = (-6.0f32, 24.0f32, 0.0f32);
            let dx = x - px;
            let dy = y - py;
            let (cz, sz) = (p.right_arm_z.cos(), p.right_arm_z.sin());
            x = px + dx * cz - dy * sz;
            y = py + dx * sz + dy * cz;
            let dy = y - py;
            let dz = z - pz;
            let (cx, sx) = (p.right_arm_x.cos(), p.right_arm_x.sin());
            y = py + dy * cx - dz * sx;
            z = pz + dy * sx + dz * cx;
        }
        Part::LeftArm => {
            let (px, py, pz) = (6.0f32, 24.0f32, 0.0f32);
            let dx = x - px;
            let dy = y - py;
            let (cz, sz) = (p.left_arm_z.cos(), p.left_arm_z.sin());
            x = px + dx * cz - dy * sz;
            y = py + dx * sz + dy * cz;
            let dy = y - py;
            let dz = z - pz;
            let (cx, sx) = (p.left_arm_x.cos(), p.left_arm_x.sin());
            y = py + dy * cx - dz * sx;
            z = pz + dy * sx + dz * cx;
        }
        Part::RightLeg => {
            let (px, py, pz) = (-2.0f32, 12.0f32, 0.0f32);
            let dy = y - py;
            let dz = z - pz;
            let (cx, sx) = (p.right_leg_x.cos(), p.right_leg_x.sin());
            y = py + dy * cx - dz * sx;
            z = pz + dy * sx + dz * cx;
            let _ = px;
        }
        Part::LeftLeg => {
            let (px, py, pz) = (2.0f32, 12.0f32, 0.0f32);
            let dy = y - py;
            let dz = z - pz;
            let (cx, sx) = (p.left_leg_x.cos(), p.left_leg_x.sin());
            y = py + dy * cx - dz * sx;
            z = pz + dy * sx + dz * cx;
            let _ = px;
        }
        Part::Head | Part::Body => {}
    }
    [x, y, z]
}

fn project(x: f32, y: f32, z: f32, yaw: f32) -> [f32; 3] {
    let (cy, sy) = (yaw.cos(), yaw.sin());
    let x1 = x * cy + z * sy;
    let z1 = -x * sy + z * cy;
    let (cp, sp) = (PITCH.cos(), PITCH.sin());
    let y1 = y * cp - z1 * sp;
    let z2 = y * sp + z1 * cp;
    [OX + x1 * SCALE, OY - y1 * SCALE, z2]
}

fn add_face(
    faces: &mut Vec<Face>,
    part: Part,
    pose: &Pose,
    yaw: f32,
    verts: [[f32; 3]; 4],
    tex: [i32; 2],
    tw: i32,
    th: i32,
    shade: f32,
) {
    let mut quad = [[0.0f32; 2]; 4];
    let mut depth = 0.0f32;
    for (i, v) in verts.iter().enumerate() {
        let m = transform_point(part, v[0], v[1], v[2], pose);
        let p = project(m[0], m[1], m[2], yaw);
        quad[i] = [p[0], p[1]];
        depth += p[2];
    }
    faces.push(Face {
        quad,
        depth: depth / 4.0,
        tx: tex[0],
        ty: tex[1],
        tw,
        th,
        shade,
    });
}

fn add_box(faces: &mut Vec<Face>, b: &BoxDef, pose: &Pose, yaw: f32, overlay: bool) {
    let inflate = if overlay { 0.5 } else { 0.0 };
    let x0 = b.bounds[0] - inflate;
    let x1 = b.bounds[1] + inflate;
    let y0 = b.bounds[2] - inflate;
    let y1 = b.bounds[3] + inflate;
    let z0 = b.bounds[4] - inflate;
    let z1 = b.bounds[5] + inflate;
    let w = (b.bounds[1] - b.bounds[0]) as i32;
    let h = (b.bounds[3] - b.bounds[2]) as i32;
    let d = (b.bounds[5] - b.bounds[4]) as i32;
    let tex = if overlay { b.overlay_tex } else { b.base_tex };

    // Front +z
    add_face(
        faces,
        b.part,
        pose,
        yaw,
        [[x0, y1, z1], [x1, y1, z1], [x1, y0, z1], [x0, y0, z1]],
        [tex[6], tex[7]],
        w,
        h,
        1.0,
    );
    // Back -z
    add_face(
        faces,
        b.part,
        pose,
        yaw,
        [[x1, y1, z0], [x0, y1, z0], [x0, y0, z0], [x1, y0, z0]],
        [tex[10], tex[11]],
        w,
        h,
        0.84,
    );
    // Right side x0
    add_face(
        faces,
        b.part,
        pose,
        yaw,
        [[x0, y1, z0], [x0, y1, z1], [x0, y0, z1], [x0, y0, z0]],
        [tex[4], tex[5]],
        d,
        h,
        0.78,
    );
    // Left side x1
    add_face(
        faces,
        b.part,
        pose,
        yaw,
        [[x1, y1, z1], [x1, y1, z0], [x1, y0, z0], [x1, y0, z1]],
        [tex[8], tex[9]],
        d,
        h,
        0.72,
    );
    // Top +y
    add_face(
        faces,
        b.part,
        pose,
        yaw,
        [[x0, y1, z0], [x1, y1, z0], [x1, y1, z1], [x0, y1, z1]],
        [tex[0], tex[1]],
        w,
        d,
        1.16,
    );
    // Bottom -y
    add_face(
        faces,
        b.part,
        pose,
        yaw,
        [[x0, y0, z1], [x1, y0, z1], [x1, y0, z0], [x0, y0, z0]],
        [tex[2], tex[3]],
        w,
        d,
        0.55,
    );
}

fn draw_frame(
    buffer: &mut [u8],
    total_width: usize,
    base_x: usize,
    base_y: usize,
    skin: &[u8],
    boxes: &[BoxDef],
    pose: &Pose,
    yaw: f32,
) {
    let mut faces = Vec::with_capacity(boxes.len() * 12);
    for b in boxes {
        add_box(&mut faces, b, pose, yaw, false);
    }
    for b in boxes {
        add_box(&mut faces, b, pose, yaw, true);
    }
    faces.sort_by(|a, b| a.depth.partial_cmp(&b.depth).unwrap_or(std::cmp::Ordering::Equal));

    for f in &faces {
        let [tl, tr, br, bl] = f.quad;
        for j in 0..f.th {
            let v0 = j as f32 / f.th as f32;
            let v1 = (j + 1) as f32 / f.th as f32;
            for i in 0..f.tw {
                let sx = f.tx + i;
                let sy = f.ty + j;
                if sx < 0 || sy < 0 || sx >= 64 || sy >= 64 {
                    continue;
                }
                let idx = ((sy * 64 + sx) * 4) as usize;
                let alpha = skin[idx + 3];
                if alpha == 0 {
                    continue;
                }
                let r = (skin[idx] as f32 * f.shade).min(255.0) as u8;
                let g = (skin[idx + 1] as f32 * f.shade).min(255.0) as u8;
                let b = (skin[idx + 2] as f32 * f.shade).min(255.0) as u8;
                let u0 = i as f32 / f.tw as f32;
                let u1 = (i + 1) as f32 / f.tw as f32;
                let p00 = lerp_quad(tl, tr, br, bl, u0, v0);
                let p10 = lerp_quad(tl, tr, br, bl, u1, v0);
                let p11 = lerp_quad(tl, tr, br, bl, u1, v1);
                let p01 = lerp_quad(tl, tr, br, bl, u0, v1);
                fill_quad(
                    buffer,
                    total_width,
                    base_x,
                    base_y,
                    &[p00, p10, p11, p01],
                    [r, g, b, alpha],
                );
            }
        }
    }
}

fn lerp_quad(tl: [f32; 2], tr: [f32; 2], br: [f32; 2], bl: [f32; 2], u: f32, v: f32) -> [f32; 2] {
    let x = (1.0 - u) * (1.0 - v) * tl[0]
        + u * (1.0 - v) * tr[0]
        + u * v * br[0]
        + (1.0 - u) * v * bl[0];
    let y = (1.0 - u) * (1.0 - v) * tl[1]
        + u * (1.0 - v) * tr[1]
        + u * v * br[1]
        + (1.0 - u) * v * bl[1];
    [x, y]
}

fn fill_quad(
    buffer: &mut [u8],
    total_width: usize,
    base_x: usize,
    base_y: usize,
    quad: &[[f32; 2]; 4],
    color: [u8; 4],
) {
    let mut ymin = f32::MAX;
    let mut ymax = f32::MIN;
    for p in quad {
        ymin = ymin.min(p[1]);
        ymax = ymax.max(p[1]);
    }
    let y_start = (ymin.floor() as i32).max(0);
    let y_end = (ymax.ceil() as i32).min(FH as i32);
    for py in y_start..y_end {
        let yc = py as f32 + 0.5;
        let mut xmin = f32::MAX;
        let mut xmax = f32::MIN;
        let mut crossings = 0;
        for e in 0..4 {
            let a = quad[e];
            let b = quad[(e + 1) % 4];
            if (a[1] <= yc && b[1] > yc) || (b[1] <= yc && a[1] > yc) {
                let t = (yc - a[1]) / (b[1] - a[1]);
                let x = a[0] + (b[0] - a[0]) * t;
                xmin = xmin.min(x);
                xmax = xmax.max(x);
                crossings += 1;
            }
        }
        if crossings < 2 {
            continue;
        }
        let x_start = (xmin.floor() as i32).max(0);
        let x_end = (xmax.ceil() as i32).min(FW as i32);
        for px in x_start..x_end {
            let xc = px as f32 + 0.5;
            if xc < xmin || xc > xmax {
                continue;
            }
            let x = base_x + px as usize;
            let y = base_y + py as usize;
            blend_pixel(buffer, total_width, x, y, color);
        }
    }
}

fn blend_pixel(buffer: &mut [u8], total_width: usize, x: usize, y: usize, src: [u8; 4]) {
    let idx = (y * total_width + x) * 4;
    let sa = src[3] as f32 / 255.0;
    if sa >= 0.999 {
        buffer[idx] = src[0];
        buffer[idx + 1] = src[1];
        buffer[idx + 2] = src[2];
        buffer[idx + 3] = 255;
        return;
    }
    let da = buffer[idx + 3] as f32 / 255.0;
    let out_a = sa + da * (1.0 - sa);
    if out_a <= 0.0001 {
        return;
    }
    for c in 0..3 {
        let s = src[c] as f32;
        let d = buffer[idx + c] as f32;
        let out = (s * sa + d * da * (1.0 - sa)) / out_a;
        buffer[idx + c] = out.clamp(0.0, 255.0) as u8;
    }
    buffer[idx + 3] = (out_a * 255.0).clamp(0.0, 255.0) as u8;
}

#[cfg(test)]
mod tests {
    #[test]
    fn generate_default_sheet() {
        super::render_sheet(
            std::path::Path::new("ui/player_default_skin.png"),
            std::path::Path::new("ui/player_default_sheet.png"),
        )
        .unwrap();
    }
}
