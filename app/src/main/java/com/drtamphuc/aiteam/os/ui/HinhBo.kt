package com.drtamphuc.aiteam.os.ui

import androidx.annotation.DrawableRes
import com.drtamphuc.aiteam.R

// Sinh từ tools/icon-app.py, đừng sửa tay.
/** Hình của cùng một ứng dụng trong từng bộ giao diện; bộ Tươi trẻ dùng hình gốc. */
@DrawableRes
fun hinhBo(@DrawableRes hinh: Int, skin: Skin): Int = when (skin) {
    Skin.TUOI_TRE -> hinh
    Skin.JADE -> when (hinh) {
        R.drawable.ap_tro_ly -> R.drawable.angoc_tro_ly
        R.drawable.ap_viec -> R.drawable.angoc_viec
        R.drawable.ap_van_phong -> R.drawable.angoc_van_phong
        R.drawable.ap_thu_muc -> R.drawable.angoc_thu_muc
        R.drawable.ap_hiu -> R.drawable.angoc_hiu
        R.drawable.ap_y_khoa -> R.drawable.angoc_y_khoa
        R.drawable.ap_ghi_chu -> R.drawable.angoc_ghi_chu
        R.drawable.ap_ky_uc -> R.drawable.angoc_ky_uc
        R.drawable.ap_viec_hom_nay -> R.drawable.angoc_viec_hom_nay
        R.drawable.ap_tu_chay -> R.drawable.angoc_tu_chay
        R.drawable.ap_tri_nho -> R.drawable.angoc_tri_nho
        R.drawable.ap_tu_hoc -> R.drawable.angoc_tu_hoc
        R.drawable.ap_ghi_am -> R.drawable.angoc_ghi_am
        R.drawable.ap_cuoc_hop -> R.drawable.angoc_cuoc_hop
        R.drawable.ap_quet -> R.drawable.angoc_quet
        R.drawable.ap_sua_anh -> R.drawable.angoc_sua_anh
        R.drawable.ap_studio -> R.drawable.angoc_studio
        R.drawable.ap_thong_bao -> R.drawable.angoc_thong_bao
        R.drawable.ap_pc -> R.drawable.angoc_pc
        R.drawable.ap_ngan -> R.drawable.angoc_ngan
        R.drawable.ap_cho -> R.drawable.angoc_cho
        R.drawable.ap_ha_tang -> R.drawable.angoc_ha_tang
        R.drawable.ap_duyet -> R.drawable.angoc_duyet
        R.drawable.ap_thiet_bi -> R.drawable.angoc_thiet_bi
        R.drawable.ap_tai_khoan -> R.drawable.angoc_tai_khoan
        R.drawable.ap_cai_dat -> R.drawable.angoc_cai_dat
        R.drawable.ap_web -> R.drawable.angoc_web
        R.drawable.ap_hom_nay -> R.drawable.angoc_hom_nay
        R.drawable.ap_them -> R.drawable.angoc_them
        R.drawable.ap_lich -> R.drawable.angoc_lich
        R.drawable.ap_sach -> R.drawable.angoc_sach
        R.drawable.ap_cong_cu -> R.drawable.angoc_cong_cu
        R.drawable.ap_suc_khoe -> R.drawable.angoc_suc_khoe
        else -> hinh
    }
    Skin.LIQUID -> when (hinh) {
        R.drawable.ap_tro_ly -> R.drawable.akinh_tro_ly
        R.drawable.ap_viec -> R.drawable.akinh_viec
        R.drawable.ap_van_phong -> R.drawable.akinh_van_phong
        R.drawable.ap_thu_muc -> R.drawable.akinh_thu_muc
        R.drawable.ap_hiu -> R.drawable.akinh_hiu
        R.drawable.ap_y_khoa -> R.drawable.akinh_y_khoa
        R.drawable.ap_ghi_chu -> R.drawable.akinh_ghi_chu
        R.drawable.ap_ky_uc -> R.drawable.akinh_ky_uc
        R.drawable.ap_viec_hom_nay -> R.drawable.akinh_viec_hom_nay
        R.drawable.ap_tu_chay -> R.drawable.akinh_tu_chay
        R.drawable.ap_tri_nho -> R.drawable.akinh_tri_nho
        R.drawable.ap_tu_hoc -> R.drawable.akinh_tu_hoc
        R.drawable.ap_ghi_am -> R.drawable.akinh_ghi_am
        R.drawable.ap_cuoc_hop -> R.drawable.akinh_cuoc_hop
        R.drawable.ap_quet -> R.drawable.akinh_quet
        R.drawable.ap_sua_anh -> R.drawable.akinh_sua_anh
        R.drawable.ap_studio -> R.drawable.akinh_studio
        R.drawable.ap_thong_bao -> R.drawable.akinh_thong_bao
        R.drawable.ap_pc -> R.drawable.akinh_pc
        R.drawable.ap_ngan -> R.drawable.akinh_ngan
        R.drawable.ap_cho -> R.drawable.akinh_cho
        R.drawable.ap_ha_tang -> R.drawable.akinh_ha_tang
        R.drawable.ap_duyet -> R.drawable.akinh_duyet
        R.drawable.ap_thiet_bi -> R.drawable.akinh_thiet_bi
        R.drawable.ap_tai_khoan -> R.drawable.akinh_tai_khoan
        R.drawable.ap_cai_dat -> R.drawable.akinh_cai_dat
        R.drawable.ap_web -> R.drawable.akinh_web
        R.drawable.ap_hom_nay -> R.drawable.akinh_hom_nay
        R.drawable.ap_them -> R.drawable.akinh_them
        R.drawable.ap_lich -> R.drawable.akinh_lich
        R.drawable.ap_sach -> R.drawable.akinh_sach
        R.drawable.ap_cong_cu -> R.drawable.akinh_cong_cu
        R.drawable.ap_suc_khoe -> R.drawable.akinh_suc_khoe
        else -> hinh
    }
    Skin.PAPER -> when (hinh) {
        R.drawable.ap_tro_ly -> R.drawable.agiay_tro_ly
        R.drawable.ap_viec -> R.drawable.agiay_viec
        R.drawable.ap_van_phong -> R.drawable.agiay_van_phong
        R.drawable.ap_thu_muc -> R.drawable.agiay_thu_muc
        R.drawable.ap_hiu -> R.drawable.agiay_hiu
        R.drawable.ap_y_khoa -> R.drawable.agiay_y_khoa
        R.drawable.ap_ghi_chu -> R.drawable.agiay_ghi_chu
        R.drawable.ap_ky_uc -> R.drawable.agiay_ky_uc
        R.drawable.ap_viec_hom_nay -> R.drawable.agiay_viec_hom_nay
        R.drawable.ap_tu_chay -> R.drawable.agiay_tu_chay
        R.drawable.ap_tri_nho -> R.drawable.agiay_tri_nho
        R.drawable.ap_tu_hoc -> R.drawable.agiay_tu_hoc
        R.drawable.ap_ghi_am -> R.drawable.agiay_ghi_am
        R.drawable.ap_cuoc_hop -> R.drawable.agiay_cuoc_hop
        R.drawable.ap_quet -> R.drawable.agiay_quet
        R.drawable.ap_sua_anh -> R.drawable.agiay_sua_anh
        R.drawable.ap_studio -> R.drawable.agiay_studio
        R.drawable.ap_thong_bao -> R.drawable.agiay_thong_bao
        R.drawable.ap_pc -> R.drawable.agiay_pc
        R.drawable.ap_ngan -> R.drawable.agiay_ngan
        R.drawable.ap_cho -> R.drawable.agiay_cho
        R.drawable.ap_ha_tang -> R.drawable.agiay_ha_tang
        R.drawable.ap_duyet -> R.drawable.agiay_duyet
        R.drawable.ap_thiet_bi -> R.drawable.agiay_thiet_bi
        R.drawable.ap_tai_khoan -> R.drawable.agiay_tai_khoan
        R.drawable.ap_cai_dat -> R.drawable.agiay_cai_dat
        R.drawable.ap_web -> R.drawable.agiay_web
        R.drawable.ap_hom_nay -> R.drawable.agiay_hom_nay
        R.drawable.ap_them -> R.drawable.agiay_them
        R.drawable.ap_lich -> R.drawable.agiay_lich
        R.drawable.ap_sach -> R.drawable.agiay_sach
        R.drawable.ap_cong_cu -> R.drawable.agiay_cong_cu
        R.drawable.ap_suc_khoe -> R.drawable.agiay_suc_khoe
        else -> hinh
    }
    Skin.OBSIDIAN -> when (hinh) {
        R.drawable.ap_tro_ly -> R.drawable.asac_tro_ly
        R.drawable.ap_viec -> R.drawable.asac_viec
        R.drawable.ap_van_phong -> R.drawable.asac_van_phong
        R.drawable.ap_thu_muc -> R.drawable.asac_thu_muc
        R.drawable.ap_hiu -> R.drawable.asac_hiu
        R.drawable.ap_y_khoa -> R.drawable.asac_y_khoa
        R.drawable.ap_ghi_chu -> R.drawable.asac_ghi_chu
        R.drawable.ap_ky_uc -> R.drawable.asac_ky_uc
        R.drawable.ap_viec_hom_nay -> R.drawable.asac_viec_hom_nay
        R.drawable.ap_tu_chay -> R.drawable.asac_tu_chay
        R.drawable.ap_tri_nho -> R.drawable.asac_tri_nho
        R.drawable.ap_tu_hoc -> R.drawable.asac_tu_hoc
        R.drawable.ap_ghi_am -> R.drawable.asac_ghi_am
        R.drawable.ap_cuoc_hop -> R.drawable.asac_cuoc_hop
        R.drawable.ap_quet -> R.drawable.asac_quet
        R.drawable.ap_sua_anh -> R.drawable.asac_sua_anh
        R.drawable.ap_studio -> R.drawable.asac_studio
        R.drawable.ap_thong_bao -> R.drawable.asac_thong_bao
        R.drawable.ap_pc -> R.drawable.asac_pc
        R.drawable.ap_ngan -> R.drawable.asac_ngan
        R.drawable.ap_cho -> R.drawable.asac_cho
        R.drawable.ap_ha_tang -> R.drawable.asac_ha_tang
        R.drawable.ap_duyet -> R.drawable.asac_duyet
        R.drawable.ap_thiet_bi -> R.drawable.asac_thiet_bi
        R.drawable.ap_tai_khoan -> R.drawable.asac_tai_khoan
        R.drawable.ap_cai_dat -> R.drawable.asac_cai_dat
        R.drawable.ap_web -> R.drawable.asac_web
        R.drawable.ap_hom_nay -> R.drawable.asac_hom_nay
        R.drawable.ap_them -> R.drawable.asac_them
        R.drawable.ap_lich -> R.drawable.asac_lich
        R.drawable.ap_sach -> R.drawable.asac_sach
        R.drawable.ap_cong_cu -> R.drawable.asac_cong_cu
        R.drawable.ap_suc_khoe -> R.drawable.asac_suc_khoe
        else -> hinh
    }
    Skin.AITREND -> when (hinh) {
        R.drawable.ap_tro_ly -> R.drawable.aneon_tro_ly
        R.drawable.ap_viec -> R.drawable.aneon_viec
        R.drawable.ap_van_phong -> R.drawable.aneon_van_phong
        R.drawable.ap_thu_muc -> R.drawable.aneon_thu_muc
        R.drawable.ap_hiu -> R.drawable.aneon_hiu
        R.drawable.ap_y_khoa -> R.drawable.aneon_y_khoa
        R.drawable.ap_ghi_chu -> R.drawable.aneon_ghi_chu
        R.drawable.ap_ky_uc -> R.drawable.aneon_ky_uc
        R.drawable.ap_viec_hom_nay -> R.drawable.aneon_viec_hom_nay
        R.drawable.ap_tu_chay -> R.drawable.aneon_tu_chay
        R.drawable.ap_tri_nho -> R.drawable.aneon_tri_nho
        R.drawable.ap_tu_hoc -> R.drawable.aneon_tu_hoc
        R.drawable.ap_ghi_am -> R.drawable.aneon_ghi_am
        R.drawable.ap_cuoc_hop -> R.drawable.aneon_cuoc_hop
        R.drawable.ap_quet -> R.drawable.aneon_quet
        R.drawable.ap_sua_anh -> R.drawable.aneon_sua_anh
        R.drawable.ap_studio -> R.drawable.aneon_studio
        R.drawable.ap_thong_bao -> R.drawable.aneon_thong_bao
        R.drawable.ap_pc -> R.drawable.aneon_pc
        R.drawable.ap_ngan -> R.drawable.aneon_ngan
        R.drawable.ap_cho -> R.drawable.aneon_cho
        R.drawable.ap_ha_tang -> R.drawable.aneon_ha_tang
        R.drawable.ap_duyet -> R.drawable.aneon_duyet
        R.drawable.ap_thiet_bi -> R.drawable.aneon_thiet_bi
        R.drawable.ap_tai_khoan -> R.drawable.aneon_tai_khoan
        R.drawable.ap_cai_dat -> R.drawable.aneon_cai_dat
        R.drawable.ap_web -> R.drawable.aneon_web
        R.drawable.ap_hom_nay -> R.drawable.aneon_hom_nay
        R.drawable.ap_them -> R.drawable.aneon_them
        R.drawable.ap_lich -> R.drawable.aneon_lich
        R.drawable.ap_sach -> R.drawable.aneon_sach
        R.drawable.ap_cong_cu -> R.drawable.aneon_cong_cu
        R.drawable.ap_suc_khoe -> R.drawable.aneon_suc_khoe
        else -> hinh
    }
    Skin.HERITAGE -> when (hinh) {
        R.drawable.ap_tro_ly -> R.drawable.aan_tro_ly
        R.drawable.ap_viec -> R.drawable.aan_viec
        R.drawable.ap_van_phong -> R.drawable.aan_van_phong
        R.drawable.ap_thu_muc -> R.drawable.aan_thu_muc
        R.drawable.ap_hiu -> R.drawable.aan_hiu
        R.drawable.ap_y_khoa -> R.drawable.aan_y_khoa
        R.drawable.ap_ghi_chu -> R.drawable.aan_ghi_chu
        R.drawable.ap_ky_uc -> R.drawable.aan_ky_uc
        R.drawable.ap_viec_hom_nay -> R.drawable.aan_viec_hom_nay
        R.drawable.ap_tu_chay -> R.drawable.aan_tu_chay
        R.drawable.ap_tri_nho -> R.drawable.aan_tri_nho
        R.drawable.ap_tu_hoc -> R.drawable.aan_tu_hoc
        R.drawable.ap_ghi_am -> R.drawable.aan_ghi_am
        R.drawable.ap_cuoc_hop -> R.drawable.aan_cuoc_hop
        R.drawable.ap_quet -> R.drawable.aan_quet
        R.drawable.ap_sua_anh -> R.drawable.aan_sua_anh
        R.drawable.ap_studio -> R.drawable.aan_studio
        R.drawable.ap_thong_bao -> R.drawable.aan_thong_bao
        R.drawable.ap_pc -> R.drawable.aan_pc
        R.drawable.ap_ngan -> R.drawable.aan_ngan
        R.drawable.ap_cho -> R.drawable.aan_cho
        R.drawable.ap_ha_tang -> R.drawable.aan_ha_tang
        R.drawable.ap_duyet -> R.drawable.aan_duyet
        R.drawable.ap_thiet_bi -> R.drawable.aan_thiet_bi
        R.drawable.ap_tai_khoan -> R.drawable.aan_tai_khoan
        R.drawable.ap_cai_dat -> R.drawable.aan_cai_dat
        R.drawable.ap_web -> R.drawable.aan_web
        R.drawable.ap_hom_nay -> R.drawable.aan_hom_nay
        R.drawable.ap_them -> R.drawable.aan_them
        R.drawable.ap_lich -> R.drawable.aan_lich
        R.drawable.ap_sach -> R.drawable.aan_sach
        R.drawable.ap_cong_cu -> R.drawable.aan_cong_cu
        R.drawable.ap_suc_khoe -> R.drawable.aan_suc_khoe
        else -> hinh
    }
}
