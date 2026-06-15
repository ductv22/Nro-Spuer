package nro.models.item;

import nro.models.player.NPoint;
import nro.models.player.Player;
import nro.models.services.Service;
import nro.models.utils.Util;
import nro.models.services.ItemTimeService;

public class ItemTime {

    public static final byte DOANH_TRAI = 0;
    public static final byte BAN_DO_KHO_BAU = 1;
    public static final byte CON_DUONG_RAN_DOC = 2;
    public static final byte KHI_GAS_HUY_DIET = 3;
    public static final byte TIME_KEO_BUA_BAO = 4;
    public static final byte TEXT_NHAN_BUA_MIEN_PHI = 5;

    public static final int TIME_ITEM = 600000;
    public static final int TIME_OPEN_POWER = 8640000;
    public static final int TIME_MAY_DO = 1800000;
    public static final int TIME_MAY_DO2 = 1800000;
    public static final long TIME_CO_BON_LA = 30 * 60 * 1000L;
    public static final int TIME_KILIS = 3600000;
    public static final int TIME_NUOC_MIA1 = 600_000;
    public static final int TIME_NUOC_MIA2 = 600_000;
    public static final int TIME_NUOC_MIA3 = 600_000;

    // Bánh (tự làm) - hiệu lực 45 phút
    public static final long TIME_BANH_TET = 45 * 60 * 1000L;
    public static final long TIME_BANH_CHUNG = 45 * 60 * 1000L;
    public static final int TIME_BANH = 45 * 60 * 1000;

    public static final int TIME_BUA_SANTA = 1800000;
    public static final int TIME_EAT_MEAL = 600000;
    public static final int TIME_CMS = 3600000;
    public static final int TIME_DK = 1800000;
    public static final int TIME_NCD = 1800000;
    public static final int TIME_HOLY_WATER = 30 * 60 * 1000;
    public static final int TIME_ITEM_1820 = 30 * 60 * 1000;
    public static final int TIME_TRUNG_THU_CAKE = 30 * 60 * 1000;
    public static final int TIME_DUOI_KHI_1045 = 30 * 60 * 1000;

    private Player player;

    public boolean isUseBoHuyet;
    public boolean isUseBoKhi;
    public boolean isUseGiapXen;
    public boolean isUseCuongNo;
    public boolean isUseAnDanh;
    public boolean isUseBoHuyet2;
    public boolean isUseBoKhi2;
    public boolean isUseGiapXen2;
    public boolean isUseCuongNo2;
    public boolean isUseAnDanh2;

    public long lastTimeBoHuyet;
    public long lastTimeBoKhi;
    public long lastTimeGiapXen;
    public long lastTimeCuongNo;
    public long lastTimeAnDanh;

    public long lastTimeBoHuyet2;
    public long lastTimeBoKhi2;
    public long lastTimeGiapXen2;
    public long lastTimeCuongNo2;
    public long lastTimeAnDanh2;

    public boolean isUseMayDo;
    public long lastTimeUseMayDo;
    public boolean isUseKhoBauX2;
    public long lastTimeUseKhoBauX2;
    public boolean isUseBuaSanta;
    public long lastTimeBuaSanta;

    public long lastTimeUseCoBonLa;
    public boolean isUseCoBonLa;

    public boolean isUseKilis;
    public long lastTimeUseKilis;

    public boolean isUseNuocMia1;
    public long lastTimeUseNuocMia1;
    public boolean isUseNuocMia2;
    public long lastTimeUseNuocMia2;
    public boolean isUseNuocMia3;
    public long lastTimeUseNuocMia3;

    public boolean isUseBanhTet;
    public long lastTimeUseBanhTet;
    public boolean isUseBanhChung;
    public long lastTimeUseBanhChung;

    public boolean isOpenPower;
    public long lastTimeOpenPower;

    public boolean isUseTDLT;
    public long lastTimeUseTDLT;
    public int timeTDLT;

    public boolean isUseRX;
    public long lastTimeUseRX;
    public int timeRX;

    public boolean isUseCMS;
    public long lastTimeUseCMS;

    public boolean isUseNCD;
    public long lastTimeUseNCD;

    public boolean isUseHolyWater;
    public long lastTimeUseHolyWater;
    public int holyWaterItemId;

    public boolean isUseItem1820;
    public long lastTimeUseItem1820;

    /**
     * Nhóm buff Trung Thu KHÔNG dùng chung: 465, 466, 472, 890, 1313.
     * 891 và 473 dùng flag riêng để có thể cộng dồn với nhóm này và với nhau.
     */
    public boolean isUseTrungThuCake;
    public long lastTimeUseTrungThuCake;
    public int itemIdTrungThuCake;

    public boolean isUseTrungThuThapCam891;
    public long lastTimeUseTrungThuThapCam891;

    public boolean isUseHopBanhTrungThu473;
    public long lastTimeUseHopBanhTrungThu473;

    public boolean isUseDuoiKhi1045;
    public long lastTimeUseDuoiKhi1045;

    public boolean isUseKhiDotExp;
    public long lastTimeUseKhiDotExp;
    public long timeLengthKhiDotExp;

    public boolean isUseGTPT;
    public long lastTimeUseGTPT;

    public boolean isUseDK;
    public long lastTimeUseDK;

    public boolean isEatMeal;
    public long lastTimeEatMeal;
    public int iconMeal;
    public int itemIdMeal;

    public boolean isEatMeal2;
    public long lastTimeEatMeal2;
    public int iconMeal2;
    public long lastTimeKhauTrang;
    public boolean isUseKhauTrang;
    public long timeLengthKilis;
    public long totalCoBonLaTime;
    public long timeLengthCoBonLa;

    public ItemTime(Player player) {
        this.player = player;
    }

    public static boolean isHolyWaterItem(int itemId) {
        return itemId >= 1841 && itemId <= 1845;
    }

    public static int getHolyWaterMultiplierById(int itemId) {
        switch (itemId) {
            case 1841:
                return 5;
            case 1842:
                return 7;
            case 1843:
                return 10;
            case 1844:
                return 15;
            case 1845:
                return 2;
            default:
                return 1;
        }
    }

    public static boolean isExclusiveTrungThuBuffItem(int itemId) {
        return itemId == 465 || itemId == 466 || itemId == 472 || itemId == 890 || itemId == 1313;
    }

    public static boolean isTrungThuBuffItem(int itemId) {
        return isExclusiveTrungThuBuffItem(itemId) || itemId == 891 || itemId == 473;
    }

    public static int getExclusiveTrungThuBuffPercentById(int itemId) {
        switch (itemId) {
            case 465:
                return 10;
            case 466:
                return 15;
            case 472:
            case 890:
            case 1313:
                return 20;
            default:
                return 0;
        }
    }

    public static int getHolyWaterPenaltyPercentById(int itemId) {
        switch (itemId) {
            case 1841:
                return 35;
            case 1842:
                return 45;
            case 1843:
                return 65;
            case 1844:
                return 85;
            case 1845:
                return 25;
            default:
                return 0;
        }
    }

    public boolean isHolyWaterActive() {
        return this.isUseHolyWater
                && isHolyWaterItem(this.holyWaterItemId)
                && !Util.canDoWithTime(this.lastTimeUseHolyWater, TIME_HOLY_WATER);
    }

    public long getHolyWaterTimeLeft() {
        if (!isHolyWaterActive()) {
            return 0L;
        }
        return Math.max(0L, (this.lastTimeUseHolyWater + TIME_HOLY_WATER) - System.currentTimeMillis());
    }

    public int getHolyWaterMultiplier() {
        return getHolyWaterMultiplierById(this.holyWaterItemId);
    }

    public int getHolyWaterPenaltyPercent() {
        return getHolyWaterPenaltyPercentById(this.holyWaterItemId);
    }

    public void clearHolyWater() {
        this.isUseHolyWater = false;
        this.lastTimeUseHolyWater = 0L;
        this.holyWaterItemId = 0;
    }

    public void update() {
        if (isEatMeal) {
            if (Util.canDoWithTime(lastTimeEatMeal, TIME_EAT_MEAL)) {
                isEatMeal = false;
                Service.gI().point(player);
            }
        }
        if (isEatMeal2) {
            if (Util.canDoWithTime(lastTimeEatMeal2, TIME_EAT_MEAL)) {
                isEatMeal2 = false;
                Service.gI().point(player);
            }
        }
        if (isUseBoHuyet) {
            if (Util.canDoWithTime(lastTimeBoHuyet, TIME_ITEM)) {
                isUseBoHuyet = false;
                Service.gI().point(player);
            }
        }

        if (isUseBoKhi) {
            if (Util.canDoWithTime(lastTimeBoKhi, TIME_ITEM)) {
                isUseBoKhi = false;
                Service.gI().point(player);
            }
        }

        if (isUseGiapXen) {
            if (Util.canDoWithTime(lastTimeGiapXen, TIME_ITEM)) {
                isUseGiapXen = false;
            }
        }
        if (isUseCuongNo) {
            if (Util.canDoWithTime(lastTimeCuongNo, TIME_ITEM)) {
                isUseCuongNo = false;
                Service.gI().point(player);
            }
        }
        if (isUseAnDanh) {
            if (Util.canDoWithTime(lastTimeAnDanh, TIME_ITEM)) {
                isUseAnDanh = false;
            }
        }

        if (isUseBoHuyet2) {
            if (Util.canDoWithTime(lastTimeBoHuyet2, TIME_ITEM)) {
                isUseBoHuyet2 = false;
                Service.gI().point(player);
            }
        }

        if (isUseBoKhi2) {
            if (Util.canDoWithTime(lastTimeBoKhi2, TIME_ITEM)) {
                isUseBoKhi2 = false;
                Service.gI().point(player);
            }
        }
        if (isUseGiapXen2) {
            if (Util.canDoWithTime(lastTimeGiapXen2, TIME_ITEM)) {
                isUseGiapXen2 = false;
            }
        }
        if (isUseCuongNo2) {
            if (Util.canDoWithTime(lastTimeCuongNo2, TIME_ITEM)) {
                isUseCuongNo2 = false;
                Service.gI().point(player);
            }
        }
        if (isUseAnDanh2) {
            if (Util.canDoWithTime(lastTimeAnDanh2, TIME_ITEM)) {
                isUseAnDanh2 = false;
            }
        }
        if (isUseCMS) {
            if (Util.canDoWithTime(lastTimeUseCMS, TIME_CMS)) {
                isUseCMS = false;
            }
        }
        if (isUseGTPT) {
            if (Util.canDoWithTime(lastTimeUseGTPT, TIME_ITEM)) {
                isUseGTPT = false;
            }
        }
        if (isUseDK) {
            if (Util.canDoWithTime(lastTimeUseDK, TIME_DK)) {
                isUseDK = false;
            }
        }
        if (isOpenPower) {
            if (Util.canDoWithTime(lastTimeOpenPower, TIME_OPEN_POWER)) {
                player.nPoint.limitPower++;
                if (player.nPoint.limitPower > NPoint.MAX_LIMIT) {
                    player.nPoint.limitPower = NPoint.MAX_LIMIT;
                }
                Service.gI().sendThongBao(player, "Giới hạn sức mạnh của bạn đã được tăng lên 1 bậc");
                isOpenPower = false;
            }
        }
        if (isUseMayDo) {
            if (Util.canDoWithTime(lastTimeUseMayDo, TIME_MAY_DO)) {
                isUseMayDo = false;
            }
        }
        if (isUseCoBonLa) {
            // ✅ FIX: nếu duration bị 0 (trường hợp dùng cũ), set lại mặc định để không bị tắt ngay
            if (timeLengthCoBonLa <= 0) {
                timeLengthCoBonLa = TIME_CO_BON_LA;
            }
            long now = System.currentTimeMillis();
            long timeLeft = (lastTimeUseCoBonLa + timeLengthCoBonLa) - now;
            if (timeLeft <= 0) {
                isUseCoBonLa = false;
                timeLengthCoBonLa = 0;
            }
        }
        if (isUseKilis) {
            long durationKilis = timeLengthKilis > 0 ? timeLengthKilis : TIME_KILIS;
            if (Util.canDoWithTime(lastTimeUseKilis, durationKilis)) {
                isUseKilis = false;
                timeLengthKilis = 0;
            }
        }
        if (isUseNuocMia1) {
            if (Util.canDoWithTime(lastTimeUseNuocMia1, TIME_NUOC_MIA1)) {
                isUseNuocMia1 = false;
                Service.gI().point(player);
            }
        }
        if (isUseNuocMia2) {
            if (Util.canDoWithTime(lastTimeUseNuocMia2, TIME_NUOC_MIA2)) {  // ✅ đúng
                isUseNuocMia2 = false;
                Service.gI().point(player);
            }
        }
        if (isUseNuocMia3) {
            if (Util.canDoWithTime(lastTimeUseNuocMia3, TIME_NUOC_MIA3)) {  // ✅ đúng
                isUseNuocMia3 = false;
                Service.gI().point(player);
            }
        }

        if (isUseBanhTet) {
        if (Util.canDoWithTime(lastTimeUseBanhTet, TIME_BANH)) {
            isUseBanhTet = false;
            Service.gI().point(player);
        }
        }
        if (isUseBanhChung) {
            if (Util.canDoWithTime(lastTimeUseBanhChung, TIME_BANH)) {
                isUseBanhChung = false;
                Service.gI().point(player);
            }
        }

        if (isUseBuaSanta) {
            if (Util.canDoWithTime(lastTimeBuaSanta, TIME_BUA_SANTA)) {
                isUseBuaSanta = false;
            }
        }
        if (isUseKhoBauX2) {
            if (Util.canDoWithTime(lastTimeUseKhoBauX2, TIME_MAY_DO2)) {
                isUseKhoBauX2 = false;
            }
        }
        if (isUseTDLT) {
            if (Util.canDoWithTime(lastTimeUseTDLT, timeTDLT)) {
                this.isUseTDLT = false;
                ItemTimeService.gI().sendCanAutoPlay(this.player);
            }
        }
        if (isUseRX) {
            if (Util.canDoWithTime(lastTimeUseRX, timeRX)) {
                isUseRX = false;
            }
        }
        if (isUseHolyWater) {
            if (!isHolyWaterActive()) {
                int lastItemId = this.holyWaterItemId;
                clearHolyWater();
                Service.gI().point(player);
                if (lastItemId > 0) {
                    Service.gI().sendThongBao(player, "Hiệu lực bình nước thánh đã hết");
                }
            }
        }
        if (isUseTrungThuCake) {
            if (Util.canDoWithTime(lastTimeUseTrungThuCake, TIME_TRUNG_THU_CAKE)) {
                isUseTrungThuCake = false;
                itemIdTrungThuCake = 0;
                Service.gI().point(player);
                Service.gI().sendThongBao(player, "Hiệu lực vật phẩm Trung Thu đã hết");
            }
        }
        if (isUseTrungThuThapCam891) {
            if (Util.canDoWithTime(lastTimeUseTrungThuThapCam891, TIME_TRUNG_THU_CAKE)) {
                isUseTrungThuThapCam891 = false;
                Service.gI().point(player);
                Service.gI().sendThongBao(player, "Hiệu lực bánh Trung Thu thập cẩm đã hết");
            }
        }
        if (isUseHopBanhTrungThu473) {
            if (Util.canDoWithTime(lastTimeUseHopBanhTrungThu473, TIME_TRUNG_THU_CAKE)) {
                isUseHopBanhTrungThu473 = false;
                Service.gI().point(player);
                Service.gI().sendThongBao(player, "Hiệu lực hộp bánh Trung Thu đã hết");
            }
        }
        if (isUseDuoiKhi1045) {
            if (Util.canDoWithTime(lastTimeUseDuoiKhi1045, TIME_DUOI_KHI_1045)) {
                isUseDuoiKhi1045 = false;
                Service.gI().point(player);
                if (player != null && player.pet != null) {
                    Service.gI().point(player.pet);
                }
                Service.gI().sendThongBao(player, "Hiệu lực Đuôi khỉ đã hết");
            }
        }
        if (isUseKhiDotExp) {
            if (timeLengthKhiDotExp <= 0) {
                timeLengthKhiDotExp = 20 * 60 * 1000L;
            }
            if (Util.canDoWithTime(lastTimeUseKhiDotExp, timeLengthKhiDotExp)) {
                isUseKhiDotExp = false;
                timeLengthKhiDotExp = 0;
                Service.gI().sendThongBao(player, "Hiệu lực x3 kinh nghiệm Khỉ đột đã hết");
            }
        }

        if (isUseItem1820) {
            if (Util.canDoWithTime(lastTimeUseItem1820, TIME_ITEM_1820)) {
                isUseItem1820 = false;
                Service.gI().sendThongBao(player, "Hiệu lực vật phẩm 1820 đã hết");
            }
        }
    }

    public boolean isTrungThuCakeActive() {
        return isUseTrungThuCake && !Util.canDoWithTime(lastTimeUseTrungThuCake, TIME_TRUNG_THU_CAKE);
    }

    public int getTrungThuCakeBuffPercent() {
        if (!isTrungThuCakeActive()) {
            return 0;
        }
        return getExclusiveTrungThuBuffPercentById(itemIdTrungThuCake);
    }

    public boolean isTrungThuThapCam891Active() {
        return isUseTrungThuThapCam891 && !Util.canDoWithTime(lastTimeUseTrungThuThapCam891, TIME_TRUNG_THU_CAKE);
    }

    public boolean isHopBanhTrungThu473Active() {
        return isUseHopBanhTrungThu473 && !Util.canDoWithTime(lastTimeUseHopBanhTrungThu473, TIME_TRUNG_THU_CAKE);
    }

    public int getTotalTrungThuHpMpDameBuffPercent() {
        int percent = getTrungThuCakeBuffPercent();
        if (isTrungThuThapCam891Active()) {
            percent += 15;
        }
        if (isHopBanhTrungThu473Active()) {
            percent += 25;
        }
        return percent;
    }

    public boolean isDuoiKhi1045Active() {
        return isUseDuoiKhi1045 && !Util.canDoWithTime(lastTimeUseDuoiKhi1045, TIME_DUOI_KHI_1045);
    }

    public boolean isKhiDotExpActive() {
        long duration = timeLengthKhiDotExp > 0 ? timeLengthKhiDotExp : 20 * 60 * 1000L;
        return isUseKhiDotExp && !Util.canDoWithTime(lastTimeUseKhiDotExp, duration);
    }

    public void dispose() {
        this.player = null;
    }
}
