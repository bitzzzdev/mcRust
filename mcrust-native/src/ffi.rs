use std::slice;

use crate::culling::{cull_aabb_batch, FrustumPlane};
use crate::math::{Vec3, AABB};
use crate::mesher::{mesh_chunk_section, LeafMask, PackedVertex, SECTION_VOLUME};

pub const MCRUST_NATIVE_API_VERSION: i32 = 100;

#[no_mangle]
pub extern "C" fn mcrust_get_version() -> i32 {
    MCRUST_NATIVE_API_VERSION
}

#[no_mangle]
pub extern "C" fn mcrust_init() -> i32 {
    // Initialization hook for native runtime
    0
}

#[no_mangle]
pub unsafe extern "C" fn mcrust_mesh_chunk_section(
    voxels_ptr: *const u8,
    leaf_mask_ptr: *const u8,
    out_vertices_ptr: *mut PackedVertex,
    max_vertices: i32,
) -> i32 {
    if voxels_ptr.is_null() || leaf_mask_ptr.is_null() || out_vertices_ptr.is_null() || max_vertices <= 0 {
        return -1;
    }

    let voxels_slice = slice::from_raw_parts(voxels_ptr, SECTION_VOLUME);
    let mut voxels_array = [0u8; SECTION_VOLUME];
    voxels_array.copy_from_slice(voxels_slice);

    let leaf_mask_slice = slice::from_raw_parts(leaf_mask_ptr, 32);
    let mut leaf_mask = LeafMask::default();
    leaf_mask.copy_from_slice(leaf_mask_slice);

    let out_slice = slice::from_raw_parts_mut(out_vertices_ptr, max_vertices as usize);
    let count = mesh_chunk_section(&voxels_array, &leaf_mask, out_slice);

    count as i32
}

#[no_mangle]
pub unsafe extern "C" fn mcrust_cull_aabb_batch(
    planes_ptr: *const FrustumPlane,
    boxes_ptr: *const AABB,
    count: i32,
    visibility_out_ptr: *mut u8,
) -> i32 {
    if planes_ptr.is_null() || boxes_ptr.is_null() || visibility_out_ptr.is_null() || count <= 0 {
        return -1;
    }

    let planes_slice = slice::from_raw_parts(planes_ptr, 6);
    let mut planes_arr = [
        planes_slice[0],
        planes_slice[1],
        planes_slice[2],
        planes_slice[3],
        planes_slice[4],
        planes_slice[5],
    ];

    let boxes = slice::from_raw_parts(boxes_ptr, count as usize);
    let vis_len = ((count as usize) + 7) / 8;
    let visibility_out = slice::from_raw_parts_mut(visibility_out_ptr, vis_len);

    let visible = cull_aabb_batch(&mut planes_arr, boxes, visibility_out);
    visible as i32
}

#[no_mangle]
pub extern "C" fn mcrust_vec3_dot(x1: f32, y1: f32, z1: f32, x2: f32, y2: f32, z2: f32) -> f32 {
    let v1 = Vec3::new(x1, y1, z1);
    let v2 = Vec3::new(x2, y2, z2);
    v1.dot(v2)
}
