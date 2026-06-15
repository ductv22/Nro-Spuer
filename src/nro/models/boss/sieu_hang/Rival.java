package nro.models.boss.sieu_hang;


import nro.models.boss.BossData;
import static nro.models.consts.BossType.PHOBAN;
import java.util.ArrayList;
import java.util.List;
import nro.models.player.Player;
import nro.models.consts.ConstPlayer;
import nro.models.skill.Skill;

public class Rival extends SuperRank {

    public Rival(Player player, Player rival) throws Exception {
        super(PHOBAN, (int) -rival.id, bossData(rival));
        this.player = rival;
        this.playerAtt = player;
    }

    public static BossData bossData(Player player) {
        List<Skill> skillList = new ArrayList<>();
        if (player.playerSkill != null && player.playerSkill.skills != null) {
            for (byte i = 0; i < player.playerSkill.skills.size(); i++) {
                Skill skill = player.playerSkill.skills.get(i);
                if (skill != null && skill.template != null && skill.point > 0
                        && skill.template.id != Skill.TU_SAT
                        && skill.template.id != Skill.QUA_CAU_KENH_KHI
                        && skill.template.id != Skill.MAKANKOSAPPO
                        && skill.template.id != Skill.TRI_THUONG) {
                    skillList.add(skill);
                }
            }
        }
        if (skillList.isEmpty()) {
            int defaultSkillId = getDefaultAttackSkillId(player.gender);
            skillTempFallback(skillList, defaultSkillId);
        }
        int[][] skillTemp = new int[skillList.size()][3];
        for (byte i = 0; i < skillList.size(); i++) {
            Skill skill = skillList.get(i);
            if (skill != null && skill.template != null && skill.point > 0
                    && skill.template.id != Skill.TU_SAT
                    && skill.template.id != Skill.QUA_CAU_KENH_KHI
                    && skill.template.id != Skill.MAKANKOSAPPO
                    && skill.template.id != Skill.TRI_THUONG) {
                skillTemp[i][0] = skill.template.id;
                skillTemp[i][1] = skill.point;
                skillTemp[i][2] = skill.coolDown;
            }
        }
        return new BossData(
                player.name,
                player.gender,
                new short[]{player.getHead(), player.getBody(), player.getLeg(), player.getFlagBag(), player.getAura(), player.getEffFront()},
                player.nPoint.dameg,
                new int[]{player.nPoint.hpg},
                new int[]{113},
                skillTemp,
                new String[]{}, //text chat 1
                new String[]{}, //text chat 2
                new String[]{}, //text chat 3
                60
        );
    }

    private static int getDefaultAttackSkillId(byte gender) {
        if (gender == ConstPlayer.NAMEC) {
            return Skill.DEMON;
        }
        if (gender == ConstPlayer.XAYDA) {
            return Skill.GALICK;
        }
        return Skill.DRAGON;
    }

    private static void skillTempFallback(List<Skill> skillList, int skillId) {
        Skill fallback = nro.models.utils.SkillUtil.createSkill(skillId, 7);
        if (fallback == null) {
            fallback = nro.models.utils.SkillUtil.createSkill(Skill.DRAGON, 7);
        }
        if (fallback == null) {
            fallback = nro.models.utils.SkillUtil.createSkill(Skill.GALICK, 7);
        }
        if (fallback != null) {
            skillList.add(fallback);
        }
    }

}
