package nro.models.services;

import nro.models.consts.ConstPlayer;
import nro.models.player.NewPet;
import nro.models.player.Pet;
import nro.models.player.Player;
import nro.models.map.service.ChangeMapService;
import nro.models.utils.SkillUtil;
import nro.models.utils.Util;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 *
 * @author By Đức Đẹp Trai
 *
 */
public class PetService {

    private static PetService instance;

    /**
     * Pool chung cho các thao tác tạo/đổi đệ tử.
     * Tránh tạo Thread mới mỗi lần dùng item hoặc đổi đệ.
     */
    private static final ScheduledExecutorService PET_EXECUTOR = Executors.newScheduledThreadPool(2, r -> {
        Thread t = new Thread(r, "PetServicePool");
        t.setDaemon(true);
        return t;
    });

    private void runAsync(Runnable task) {
        PET_EXECUTOR.execute(task);
    }

    private void chatPetLater(Player player, String text) {
        PET_EXECUTOR.schedule(() -> {
            try {
                if (player != null && player.pet != null) {
                    Service.gI().chatJustForMe(player, player.pet, text);
                }
            } catch (Exception ignored) {
            }
        }, 1, TimeUnit.SECONDS);
    }

    public static PetService gI() {
        if (instance == null) {
            instance = new PetService();
        }
        return instance;
    }

    public void createNormalPet(Player player, int gender, byte... limitPower) {
        runAsync(() -> {
            try {
                createNewPet(player, false, false, false, false, false, (byte) gender);
                if (limitPower != null && limitPower.length == 1) {
                    player.pet.nPoint.limitPower = limitPower[0];
                }
                chatPetLater(player, "Xin hãy thu nhận tao làm đệ tử");
            } catch (Exception ignored) {
            }
        });
    }

    public void createNormalPet(Player player, byte... limitPower) {
        runAsync(() -> {
            try {
                createNewPet(player, false, false, false, false, false);
                if (limitPower != null && limitPower.length == 1) {
                    player.pet.nPoint.limitPower = limitPower[0];
                }
                chatPetLater(player, "Xin hãy thu nhận tao làm đệ tử");
            } catch (Exception ignored) {
            }
        });
    }

    public void createMabuPet(Player player, int gender, byte... limitPower) {
        runAsync(() -> {
            try {
                createNewPet(player, true, false, false, false, false, (byte) gender);
                if (limitPower != null && limitPower.length == 1) {
                    player.pet.nPoint.limitPower = limitPower[0];
                }
                chatPetLater(player, "Oa oa oa...");
            } catch (Exception ignored) {
            }
        });
    }

    public void createMabuPet(Player player, byte... limitPower) {
        runAsync(() -> {
            try {
                createNewPet(player, true, false, false, false, false);
                if (limitPower != null && limitPower.length == 1) {
                    player.pet.nPoint.limitPower = limitPower[0];
                }
                chatPetLater(player, "Oa oa oa...");
            } catch (Exception ignored) {
            }
        });
    }

    public void createUubPet(Player player, byte... limitPower) {
        runAsync(() -> {
            try {
                createNewPet(player, false, true, false, false, false, (byte) player.gender);
                if (limitPower != null && limitPower.length == 1) {
                    player.pet.nPoint.limitPower = limitPower[0];
                }
                chatPetLater(player, "Xin hãy thu nhận tao làm đệ tử");
            } catch (Exception ignored) {
            }
        });
    }
    
    public void createJirenPet(Player player, byte... limitPower) {
        runAsync(() -> {
            try {
                createNewPet(player, false, false, false, true, false, (byte) player.gender);
                if (limitPower != null && limitPower.length == 1) {
                    player.pet.nPoint.limitPower = limitPower[0];
                }
                chatPetLater(player, "Xin hãy thu nhận tao làm đệ tử");
            } catch (Exception ignored) {
            }
        });
    }

    public void createKidBeerPet(Player player, byte... limitPower) {
        runAsync(() -> {
            try {
                createNewPet(player, false, false, true, false, false, (byte) player.gender);
                if (limitPower != null && limitPower.length == 1) {
                    player.pet.nPoint.limitPower = limitPower[0];
                }
                chatPetLater(player, "Hãy hợp tác với ta, Kakarot!");
            } catch (Exception ignored) {
            }
        });
    }
    public void createKidKakarotPet(Player player, byte... limitPower) {
        runAsync(() -> {
            try {
                createNewPet(player, false, false, false, false, true, (byte) player.gender);

                if (limitPower != null && limitPower.length == 1) {
                    player.pet.nPoint.limitPower = limitPower[0];
                }

                chatPetLater(player, "Con là Kid Kakarot đây!");
            } catch (Exception ignored) {
            }
        });
    }

    public void changeNormalPet(Player player, int gender) {
        byte limitPower = player.pet.nPoint.limitPower;
        if (player.fusion.typeFusion != ConstPlayer.NON_FUSION) {
            player.pet.unFusion();
        }
        ChangeMapService.gI().exitMap(player.pet);
        player.pet.dispose();
        player.pet = null;
        createNormalPet(player, gender, limitPower);
    }

    public void changeNormalPet(Player player) {
        byte limitPower = player.pet.nPoint.limitPower;
        if (player.fusion.typeFusion != ConstPlayer.NON_FUSION) {
            player.pet.unFusion();
        }
        ChangeMapService.gI().exitMap(player.pet);
        player.pet.dispose();
        player.pet = null;
        createNormalPet(player, limitPower);
    }

    public void changeMabuPet(Player player) {
        byte limitPower = player.pet.nPoint.limitPower;
        if (player.fusion.typeFusion != ConstPlayer.NON_FUSION) {
            player.pet.unFusion();
        }
        ChangeMapService.gI().exitMap(player.pet);
        player.pet.dispose();
        player.pet = null;
        createMabuPet(player, limitPower);
    }

    /**
     * Đổi đệ Mabư bằng Bình hút năng lượng (item 1795).
     * Chỉ giữ lại chỉ số gốc của đệ cũ, không lấy chỉ số cộng thêm từ trang bị/vật phẩm.
     */
    public void changeKilisPetPreserveBaseStats(Player player, byte typePet) {
        if (player == null || player.pet == null || player.pet.nPoint == null
                || (typePet != 2 && typePet != 3 && typePet != 4)) {
            return;
        }

        final Pet oldPet = player.pet;
        final long oldPower = oldPet.nPoint.power;
        final byte oldLimitPower = oldPet.nPoint.limitPower;
        final int oldHpG = oldPet.nPoint.hpg;
        final int oldMpG = oldPet.nPoint.mpg;
        final int oldDameG = oldPet.nPoint.dameg;
        final int oldDefG = oldPet.nPoint.defg;
        final int oldCritG = oldPet.nPoint.critg;

        runAsync(() -> {
            try {
                // Không đổi nhầm nếu trong lúc chờ xử lý người chơi đã có đệ khác.
                if (player.pet != oldPet) {
                    return;
                }
                if (player.fusion != null && player.fusion.typeFusion != ConstPlayer.NON_FUSION) {
                    oldPet.unFusion();
                }
                try {
                    ChangeMapService.gI().exitMap(oldPet);
                } catch (Exception ignored) {
                }
                oldPet.dispose();
                player.pet = null;

                switch (typePet) {
                    case 2:
                        createNewPet(player, false, true, false, false, false, (byte) player.gender);
                        break;
                    case 3:
                        createNewPet(player, false, false, true, false, false, (byte) player.gender);
                        break;
                    case 4:
                        createNewPet(player, false, false, false, true, false, (byte) player.gender);
                        break;
                    default:
                        return;
                }

                Pet newPet = player.pet;
                if (newPet == null || newPet.nPoint == null) {
                    return;
                }

                // Giữ nguyên sức mạnh, giới hạn sức mạnh và toàn bộ chỉ số gốc của đệ Mabư cũ.
                newPet.nPoint.power = oldPower;
                newPet.nPoint.limitPower = oldLimitPower;
                newPet.nPoint.hpg = oldHpG;
                newPet.nPoint.mpg = oldMpG;
                newPet.nPoint.dameg = oldDameG;
                newPet.nPoint.defg = oldDefG;
                newPet.nPoint.critg = oldCritG;

                // Tiềm năng chưa cộng được reset, thể lực luôn trở về trạng thái bình thường.
                newPet.nPoint.tiemNang = 0;
                newPet.nPoint.stamina = 1000;
                newPet.nPoint.maxStamina = 1000;
                newPet.nPoint.calPoint();
                newPet.nPoint.setFullHpMp();

                chatPetLater(player, typePet == 3
                        ? "Hãy hợp tác với ta, Kakarot!"
                        : "Xin hãy thu nhận tao làm đệ tử");
            } catch (Exception ignored) {
            }
        });
    }

    public void changeUubPet(Player player) {
        if (player.pet == null) {
            return;
        }
        final byte gender = player.pet.gender;
        final byte limitPower = player.pet.nPoint.limitPower;
        if (player.fusion.typeFusion != ConstPlayer.NON_FUSION) {
            player.pet.unFusion();
        }
        ChangeMapService.gI().exitMap(player.pet);
        player.pet.dispose();
        player.pet = null;
        createUubPet(player, gender, limitPower);
    }

    public void changeKidBeerPet(Player player) {
        if (player.pet == null) {
            return;
        }
        final byte gender = player.pet.gender;
        final byte limitPower = player.pet.nPoint.limitPower;
        if (player.fusion.typeFusion != ConstPlayer.NON_FUSION) {
            player.pet.unFusion();
        }
        ChangeMapService.gI().exitMap(player.pet);
        player.pet.dispose();
        player.pet = null;
        createKidBeerPet(player, gender, limitPower);
    }
    
    public void changeJirenPet(Player player) {
        if (player.pet == null) {
            return;
        }
        final byte gender = player.pet.gender;
        final byte limitPower = player.pet.nPoint.limitPower;
        if (player.fusion.typeFusion != ConstPlayer.NON_FUSION) {
            player.pet.unFusion();
        }
        ChangeMapService.gI().exitMap(player.pet);
        player.pet.dispose();
        player.pet = null;
        createJirenPet(player, gender, limitPower);
    }
        public void changeKakarotPet(Player player) {
        if (player.pet == null) {
            return;
        }
        final byte gender = player.pet.gender;
        final byte limitPower = player.pet.nPoint.limitPower;
        if (player.fusion.typeFusion != ConstPlayer.NON_FUSION) {
            player.pet.unFusion();
        }
        ChangeMapService.gI().exitMap(player.pet);
        player.pet.dispose();
        player.pet = null;
        createJirenPet(player, gender, limitPower);
    }
    public void changeMabuPet(Player player, int gender) {
        byte limitPower = player.pet.nPoint.limitPower;
        if (player.fusion.typeFusion != ConstPlayer.NON_FUSION) {
            player.pet.unFusion();
        }
        ChangeMapService.gI().exitMap(player.pet);
        player.pet.dispose();
        player.pet = null;
        createMabuPet(player, gender, limitPower);
    }

    public void changeNamePet(Player player, String name) {
        try {
            if (!InventoryService.gI().isExistItemBag(player, 400)) {
                Service.gI().sendThongBao(player, "Bạn cần thẻ đặt tên đệ tử, mua tại Santa");
                return;
            } else if (Util.haveSpecialCharacter(name)) {
                Service.gI().sendThongBao(player, "Tên không được chứa ký tự đặc biệt");
                return;
            } else if (name.length() > 10) {
                Service.gI().sendThongBao(player, "Tên quá dài");
                return;
            }
            ChangeMapService.gI().exitMap(player.pet);
            player.pet.name = "$" + name.toLowerCase().trim();
            InventoryService.gI().subQuantityItemsBag(player, InventoryService.gI().findItemBag(player, 400), 1);
            chatPetLater(player, "Cảm ơn sư phụ đã đặt cho con tên " + name);
        } catch (Exception ex) {

        }
    }

    private int[] getDataPetNormal() {
        int[] petData = new int[5];
        petData[0] = Util.nextInt(40, 105) * 20; //hp
        petData[1] = Util.nextInt(40, 105) * 20; //mp
        petData[2] = Util.nextInt(20, 45); //dame
        petData[3] = Util.nextInt(9, 50); //def
        petData[4] = Util.nextInt(0, 2); //crit
        return petData;
    }

    private int[] getDataPetMabu() {
        int[] petData = new int[5];
        petData[0] = Util.nextInt(40, 105) * 20; //hp
        petData[1] = Util.nextInt(40, 105) * 20; //mp
        petData[2] = Util.nextInt(50, 120); //dame
        petData[3] = Util.nextInt(9, 50); //def
        petData[4] = Util.nextInt(0, 2); //crit
        return petData;
    }

    private int[] getDataPetUub() {
        int[] petData = new int[5];
        petData[0] = 400_000; // hp
        petData[1] = 400_000; // mp
        petData[2] = 20_000;  // dame
        petData[3] = Util.nextInt(9, 50); //def
        petData[4] = Util.nextInt(0, 2); //crit
        return petData;
    }

    private int[] getDataPetKidBeer() {
        int[] petData = new int[5];
        petData[0] = 400_000; // hp
        petData[1] = 400_000; // mp
        petData[2] = 20_000;  // dame
        petData[3] = Util.nextInt(9, 50); //def
        petData[4] = Util.nextInt(0, 2); //crit
        return petData;
    }
    
    private int[] getDataPetJiren() {
        int[] petData = new int[5];
        petData[0] = 400_000; // hp
        petData[1] = 400_000; // mp
        petData[2] = 20_000;  // dame
        petData[3] = Util.nextInt(9, 50); //def
        petData[4] = Util.nextInt(0, 2); //crit
        return petData;
    }
        private int[] getDataPetKidKakarot() {
    int[] petData = new int[5];
    petData[0] = 400_000; // hp
    petData[1] = 400_000; // mp
    petData[2] = 20_000;  // dame
    petData[3] = Util.nextInt(9, 50); // def
    petData[4] = Util.nextInt(0, 2);  // crit
    return petData;
}

    private void createNewPet(Player player,
        boolean isMabu, boolean isUub, boolean isKidBeer, boolean isJiren, boolean isKidKakarot,
        byte... gender) {

        int[] data;

        if (isMabu) {
            data = getDataPetMabu();
        } else if (isUub) {
            data = getDataPetUub();
        } else if (isKidBeer) {
            data = getDataPetKidBeer();
        } else if (isJiren) {
            data = getDataPetJiren();        
        } else if (isKidKakarot) {
    data = getDataPetKidKakarot();
}
        else {
            data = getDataPetNormal();
        }

        Pet pet = new Pet(player);

        pet.name = "$" + (isMabu ? "Mabư"
        : isUub ? "Uub"
        : isKidBeer ? "Kid Beer"
        : isJiren ? "Kid Jiren"
        : isKidKakarot ? "Kid Kakarot"
        : "Đệ tử");


        pet.gender = (gender != null && gender.length != 0) ? gender[0] : (byte) Util.nextInt(0, 2);

        pet.id = player.isPl() ? -player.id : -Math.abs(player.id) - 100000;

        pet.nPoint.power = isUub ? 40000000000L
        : isMabu ? 1500000L
        : isKidBeer ? 40000000000L
        : isJiren ? 40000000000L
        : isKidKakarot ? 40000000000L
        : 2000L;


        pet.typePet = (byte) (isMabu ? 1
        : isUub ? 2
        : isKidBeer ? 3
        : isJiren ? 4
        : isKidKakarot ? 5
        : 0);


        pet.nPoint.stamina = 1000;
        pet.nPoint.maxStamina = 1000;
        pet.nPoint.hpg = data[0];
        pet.nPoint.mpg = data[1];
        pet.nPoint.dameg = data[2];
        pet.nPoint.defg = data[3];
        pet.nPoint.critg = data[4];

        int itemBodySize = 7;
        if (pet.typePet == 2 || pet.typePet == 3 || pet.typePet == 4 || pet.typePet == 5) {
		itemBodySize = 9;
	}

        for (int i = 0; i < itemBodySize; i++) {
            pet.inventory.itemsBody.add(ItemService.gI().createItemNull());
        }

        pet.playerSkill.skills.add(SkillUtil.createSkill(Util.nextInt(0, 2) * 2, 1));
        // Tổng 5 slot kỹ năng: skill 5 là tuyệt kỹ mở ở mốc 60 tỷ SM.
        for (int i = 0; i < 4; i++) {
            pet.playerSkill.skills.add(SkillUtil.createEmptySkill());
        }

        pet.nPoint.setFullHpMp();
        player.pet = pet;
    }

    /**
     * Tạo đệ cho chức năng "Mua đệ" (Quy Lão Kame) theo mốc đệ thường.
     * - Không ảnh hưởng các hàm create/change pet hiện có.
     * - Chỉ số (HP/MP/Dame/Def) = chỉ số đệ thường * multiplier.
     * - typePet:
     *   2 = Uub, 3 = Kid Beer, 4 = Kid Jiren, 5 = Kid Kakarot
     */
public void createShopSpecialPet(Player player, byte typePet, double multiplier) {
        try {
            // Chỉ dùng cho chức năng "Mua đệ" (Quy Lão Kame)
            // Theo yêu cầu:
            // - Người chơi phải có đệ tử trước khi mua đệ mới
            // - Đệ mới giữ nguyên hành tinh/giới tính theo đệ tử hiện tại
            // - Khi mua: đệ có SM 1tr5
            // - HP/KI random 10.000-20.000 (tuyệt đối không trùng nhau)
            // - SĐ 40-150, Giáp 100-500, Chí mạng 0-5%
            // - % cộng thêm (mỗi bậc +30%) sẽ được tính KHI HỢP THỂ (Porata), không cộng vào chỉ số gốc lúc mua.
            if (player == null || player.pet == null) {
                return;
            }

            final byte petGender = player.pet.gender;

            // Nếu đang có đệ cũ thì dọn sạch trước
            if (player.pet != null) {
                try {
                    if (player.fusion != null && player.fusion.typeFusion != ConstPlayer.NON_FUSION) {
                        player.pet.unFusion();
                    }
                } catch (Exception ignored) {
                }

                try {
                    ChangeMapService.gI().exitMap(player.pet);
                } catch (Exception ignored) {
                }

                try {
                    player.pet.dispose();
                } catch (Exception ignored) {
                }
                player.pet = null;
            }

            // Random chỉ số theo yêu cầu
            int hp = Util.nextInt(10_000, 20_000);
            int mp;
            do {
                mp = Util.nextInt(10_000, 20_000);
            } while (mp == hp);
            int dame = Util.nextInt(50, 350);
            int def = Util.nextInt(100, 800);
            int crit = Util.nextInt(0, 8);

            Pet pet = new Pet(player);
            pet.isNewPet = false;

            String petName = switch (typePet) {
                case 2 -> "Uub";
                case 3 -> "Kid Beer";
                case 4 -> "Kid Jiren";
                case 5 -> "Kid Kakarot";
                default -> "Đệ tử";
            };
            pet.name = "$" + petName;

            // Giữ nguyên hành tinh/giới tính theo đệ tử hiện tại của người chơi
            pet.gender = petGender;

            pet.id = player.isPl() ? -player.id : -Math.abs(player.id) - 100000;
            pet.typePet = typePet;
            pet.type = typePet; // đồng bộ để coi là đệ VIP ngay lúc mua
            pet.nPoint.power = 1_500_000L;
            pet.nPoint.stamina = 1000;
            pet.nPoint.maxStamina = 1000;

            pet.nPoint.hpg = hp;
            pet.nPoint.mpg = mp;
            pet.nPoint.dameg = dame;
            pet.nPoint.defg = def;
            pet.nPoint.critg = crit;

            int itemBodySize = 7;
            if (pet.typePet == 2 || pet.typePet == 3 || pet.typePet == 4 || pet.typePet == 5) {
                itemBodySize = 9;
            }
            for (int i = 0; i < itemBodySize; i++) {
                pet.inventory.itemsBody.add(ItemService.gI().createItemNull());
            }

            pet.playerSkill.skills.add(SkillUtil.createSkill(Util.nextInt(0, 2) * 2, 1));
            // Tổng 5 slot kỹ năng: skill 5 là tuyệt kỹ mở ở mốc 60 tỷ SM.
            for (int i = 0; i < 4; i++) {
                pet.playerSkill.skills.add(SkillUtil.createEmptySkill());
            }

            pet.nPoint.setFullHpMp();
            player.pet = pet;

            try {
                Service.gI().chatJustForMe(player, player.pet, "Xin hãy thu nhận tao làm đệ tử");
            } catch (Exception ignored) {
            }
        } catch (Exception ignored) {
        }
    }

    public static void Pet2(Player pl, int h, int b, int l) {
        if (pl.newPet != null) {
            pl.newPet.dispose();
        }
        pl.newPet = new NewPet(pl, (short) h, (short) b, (short) l);
        pl.newPet.name = "$";
        pl.newPet.gender = pl.gender;
        pl.newPet.nPoint.tiemNang = 1;
        pl.newPet.nPoint.power = 1;
        pl.newPet.nPoint.limitPower = 1;
        pl.newPet.nPoint.hpg = 500000000;
        pl.newPet.nPoint.mpg = 500000000;
        pl.newPet.nPoint.hp = 500000000;
        pl.newPet.nPoint.mp = 500000000;
        pl.newPet.nPoint.dameg = 1;
        pl.newPet.nPoint.defg = 1;
        pl.newPet.nPoint.critg = 1;
        pl.newPet.nPoint.stamina = 1;
        pl.newPet.nPoint.setBasePoint();
        pl.newPet.nPoint.setFullHpMp();
    }
}
