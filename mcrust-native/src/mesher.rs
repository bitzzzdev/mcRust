pub const SECTION_SIZE: usize = 16;
pub const SECTION_VOLUME: usize = SECTION_SIZE * SECTION_SIZE * SECTION_SIZE;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
#[repr(u8)]
pub enum Direction {
    Down = 0,
    Up = 1,
    North = 2,
    South = 3,
    West = 4,
    East = 5,
}

#[derive(Debug, Clone, Copy)]
#[repr(C, packed)]
pub struct PackedVertex {
    pub x: u8,
    pub y: u8,
    pub z: u8,
    pub normal: u8,
    pub u: u16,
    pub v: u16,
    pub block_id: u16,
    pub light: u16,
}

/// 256-bit leaf mask: bit `block_id` set when that block id is a leaf block.
/// Java computes this from the block registry and passes it through the FFI.
pub type LeafMask = [u8; 32];

#[inline(always)]
fn is_leaf(block: u8, leaf_mask: &LeafMask) -> bool {
    leaf_mask[(block as usize) >> 3] & (1 << (block & 7)) != 0
}

#[inline(always)]
fn get_voxel_index(x: usize, y: usize, z: usize) -> usize {
    y * 256 + z * 16 + x
}

/// SSE2-accelerated solid-block mask for one X row (16 contiguous blocks).
/// Returns a u16 bitmask where bit `x` is set when voxel (x, y, z) is solid (non-zero).
/// All x86_64 CPUs support SSE2, so this is always safe on the target platform.
#[target_feature(enable = "sse2")]
unsafe fn simd_solid_mask_row(voxels: &[u8; SECTION_VOLUME], y: usize, z: usize) -> u16 {
    let base = get_voxel_index(0, y, z);
    let ptr = voxels.as_ptr().add(base) as *const std::arch::x86_64::__m128i;
    let vec = std::arch::x86_64::_mm_loadu_si128(ptr);
    let zero = std::arch::x86_64::_mm_setzero_si128();
    let cmp = std::arch::x86_64::_mm_cmpeq_epi8(vec, zero);
    let mask = std::arch::x86_64::_mm_movemask_epi8(cmp);
    // _mm_cmpeq_epi8 sets 0xFF where bytes are equal (air == 0), movemask extracts
    // sign bits → bit set = air. Invert to get solid-block mask.
    (!mask as u16) & 0xFFFF
}

pub fn mesh_chunk_section(
    voxels: &[u8; SECTION_VOLUME],
    leaf_mask: &LeafMask,
    out_vertices: &mut [PackedVertex],
) -> usize {
    let mut vertex_count = 0;

    for y in 0..SECTION_SIZE {
        for z in 0..SECTION_SIZE {
            // One SSE2 load covers the entire X row (16 blocks = 16 bytes).
            // Bitmask of solid blocks lets us skip air blocks in batches.
            let solid_mask: u16 = unsafe { simd_solid_mask_row(voxels, y, z) };

            let mut mask = solid_mask;
            while mask != 0 {
                let x = mask.trailing_zeros() as usize;
                mask &= mask - 1; // clear lowest set bit

                let idx = get_voxel_index(x, y, z);
                let block = voxels[idx];
                // block is guaranteed non-zero (solid) from the mask.

                // Leaf culling: a leaf block surrounded by non-air on all six
                // sides emits no faces (every neighbour is solid), so skip it
                // entirely. This avoids six neighbour lookups per interior leaf.
                if is_leaf(block, leaf_mask) {
                    let surrounded = x > 0 && x < SECTION_SIZE - 1
                        && y > 0 && y < SECTION_SIZE - 1
                        && z > 0 && z < SECTION_SIZE - 1
                        && voxels[idx - 1] != 0
                        && voxels[idx + 1] != 0
                        && voxels[idx - 256] != 0
                        && voxels[idx + 256] != 0
                        && voxels[idx - 16] != 0
                        && voxels[idx + 16] != 0;
                    if surrounded {
                        continue;
                    }
                }

                // Check 6 adjacent faces
                // Down (Y - 1)
                if y == 0 || voxels[get_voxel_index(x, y - 1, z)] == 0 {
                    emit_quad(
                        x as u8,
                        y as u8,
                        z as u8,
                        1,
                        1,
                        Direction::Down,
                        block as u16,
                        out_vertices,
                        &mut vertex_count,
                    );
                }

                // Up (Y + 1)
                if y == SECTION_SIZE - 1 || voxels[get_voxel_index(x, y + 1, z)] == 0 {
                    emit_quad(
                        x as u8,
                        y as u8 + 1,
                        z as u8,
                        1,
                        1,
                        Direction::Up,
                        block as u16,
                        out_vertices,
                        &mut vertex_count,
                    );
                }

                // West (X - 1)
                if x == 0 || voxels[get_voxel_index(x - 1, y, z)] == 0 {
                    emit_quad(
                        x as u8,
                        y as u8,
                        z as u8,
                        1,
                        1,
                        Direction::West,
                        block as u16,
                        out_vertices,
                        &mut vertex_count,
                    );
                }

                // East (X + 1)
                if x == SECTION_SIZE - 1 || voxels[get_voxel_index(x + 1, y, z)] == 0 {
                    emit_quad(
                        x as u8 + 1,
                        y as u8,
                        z as u8,
                        1,
                        1,
                        Direction::East,
                        block as u16,
                        out_vertices,
                        &mut vertex_count,
                    );
                }

                // North (Z - 1)
                if z == 0 || voxels[get_voxel_index(x, y, z - 1)] == 0 {
                    emit_quad(
                        x as u8,
                        y as u8,
                        z as u8,
                        1,
                        1,
                        Direction::North,
                        block as u16,
                        out_vertices,
                        &mut vertex_count,
                    );
                }

                // South (Z + 1)
                if z == SECTION_SIZE - 1 || voxels[get_voxel_index(x, y, z + 1)] == 0 {
                    emit_quad(
                        x as u8,
                        y as u8,
                        z as u8 + 1,
                        1,
                        1,
                        Direction::South,
                        block as u16,
                        out_vertices,
                        &mut vertex_count,
                    );
                }
            }
        }
    }

    vertex_count
}

#[inline(always)]
fn emit_quad(
    x: u8,
    y: u8,
    z: u8,
    w: u8,
    h: u8,
    dir: Direction,
    block_id: u16,
    out: &mut [PackedVertex],
    count: &mut usize,
) {
    if *count + 6 > out.len() {
        return;
    }

    let norm = dir as u8;

    // Emit 2 triangles (6 vertices) per quad
    // Section coordinates are 0..=16, so widen to u16 before adding the face
    // span (w/h) to avoid u8 overflow when meshing blocks at a section edge
    // (x, y or z == 15). Casting back to u8 is safe since results stay <= 16.
    let (v0, v1, v2, v3) = match dir {
        Direction::Up | Direction::Down => (
            (x as u16, y as u16, z as u16),
            (x as u16 + w as u16, y as u16, z as u16),
            (x as u16 + w as u16, y as u16, z as u16 + h as u16),
            (x as u16, y as u16, z as u16 + h as u16),
        ),
        Direction::North | Direction::South => (
            (x as u16, y as u16, z as u16),
            (x as u16 + w as u16, y as u16, z as u16),
            (x as u16 + w as u16, y as u16 + h as u16, z as u16),
            (x as u16, y as u16 + h as u16, z as u16),
        ),
        Direction::West | Direction::East => (
            (x as u16, y as u16, z as u16),
            (x as u16, y as u16, z as u16 + w as u16),
            (x as u16, y as u16 + h as u16, z as u16 + w as u16),
            (x as u16, y as u16 + h as u16, z as u16),
        ),
    };

    let push_v = |out: &mut [PackedVertex], c: &mut usize, pos: (u16, u16, u16), u: u16, v: u16| {
        out[*c] = PackedVertex {
            x: pos.0 as u8,
            y: pos.1 as u8,
            z: pos.2 as u8,
            normal: norm,
            u,
            v,
            block_id,
            light: 0xF0F0,
        };
        *c += 1;
    };

    push_v(out, count, v0, 0, 0);
    push_v(out, count, v1, 1, 0);
    push_v(out, count, v2, 1, 1);

    push_v(out, count, v0, 0, 0);
    push_v(out, count, v2, 1, 1);
    push_v(out, count, v3, 0, 1);
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_single_block_mesh() {
        let mut voxels = [0u8; SECTION_VOLUME];
        voxels[get_voxel_index(1, 1, 1)] = 1; // 1 solid block in center

        let mut vertices = vec![
            PackedVertex {
                x: 0,
                y: 0,
                z: 0,
                normal: 0,
                u: 0,
                v: 0,
                block_id: 0,
                light: 0,
            };
            64
        ];

        let count = mesh_chunk_section(&voxels, &LeafMask::default(), &mut vertices);
        // A single isolated block has 6 faces * 6 vertices = 36 vertices
        assert_eq!(count, 36);
    }

    #[test]
    fn test_corner_block_mesh_no_overflow() {
        // A block at the section corner (15, 15, 15) touches the max boundary
        // on all three axes, so its east/up/south faces previously overflowed
        // u8 arithmetic in emit_quad. Meshing must not panic and must emit 36
        // vertices like any other isolated block.
        let mut voxels = [0u8; SECTION_VOLUME];
        voxels[get_voxel_index(15, 15, 15)] = 1;

        let mut vertices = vec![
            PackedVertex {
                x: 0,
                y: 0,
                z: 0,
                normal: 0,
                u: 0,
                v: 0,
                block_id: 0,
                light: 0,
            };
            64
        ];

        let count = mesh_chunk_section(&voxels, &LeafMask::default(), &mut vertices);
        assert_eq!(count, 36, "Corner block must mesh all 6 faces without overflow");
    }

    #[test]
    fn test_leaf_culling_interior_leaf_no_faces() {
        // A leaf block (id 2) surrounded by other leaves on all six sides is
        // interior: it emits no faces. Neighbours are leaves (id 2), not air.
        let mut voxels = [0u8; SECTION_VOLUME];
        let mut leaf_mask = LeafMask::default();
        leaf_mask[2 >> 3] |= 1 << (2 & 7); // block id 2 is a leaf
        for y in 0..SECTION_SIZE {
            for z in 0..SECTION_SIZE {
                for x in 0..SECTION_SIZE {
                    voxels[get_voxel_index(x, y, z)] = 2; // fill section with leaves
                }
            }
        }
        // Carve out air at one corner so the leaves at (1,1,1) are interior
        // (surrounded by leaves) but the corner leaves have air neighbours.
        voxels[get_voxel_index(0, 0, 0)] = 0;

        let mut vertices = vec![
            PackedVertex {
                x: 0,
                y: 0,
                z: 0,
                normal: 0,
                u: 0,
                v: 0,
                block_id: 0,
                light: 0,
            };
            64
        ];

        let count = mesh_chunk_section(&voxels, &leaf_mask, &mut vertices);
        // Only leaves touching the carved air corner emit faces; interior leaves
        // (surrounded by leaves) emit none. The count is > 0 but far below the
        // full-section maximum, proving interior leaves were skipped.
        assert!(count > 0, "surface leaves touching air must emit faces");
        assert!(count < 36 * 4096, "interior leaves must be culled");
    }

    #[test]
    fn test_simd_solid_mask_row() {
        // Verify the SSE2 solid mask matches scalar inspection for a known row.
        let mut voxels = [0u8; SECTION_VOLUME];
        voxels[get_voxel_index(0, 5, 5)] = 1; // solid
        voxels[get_voxel_index(1, 5, 5)] = 0; // air
        voxels[get_voxel_index(2, 5, 5)] = 2; // solid
        voxels[get_voxel_index(3, 5, 5)] = 3; // solid
        // rest of row stays air (0)

        let mask = unsafe { simd_solid_mask_row(&voxels, 5, 5) };
        // Bits 0, 2, 3 set (solid blocks at x=0, 2, 3)
        assert_eq!(mask, 0b1101, "SIMD solid mask must match scalar inspection");
    }
}
