package nro.models.npc_list;

import nro.models.consts.ConstNpc;
import nro.models.npc.Npc;
import nro.models.player.Player;
import nro.models.services.Service;
import nro.models.services.TaskService;

/**
 * NPC Berry (tempId = 71)
 *
 * Nhiệm vụ liên quan:
 *  - Task 30: Đưa Berry về gặp Quy Lão (cõng Berry giống nhiệm vụ 3_2)
 */
public class Berry extends Npc {

    public Berry(int mapId, int status, int cx, int cy, int tempId, int avartar) {
        super(mapId, status, cx, cy, tempId, avartar);
    }

    @Override
    public void openBaseMenu(Player player) {
        if (!canOpenNpc(player)) {
            return;
        }

        // ===================== TASK 30 - BERRY (NPC 71) =====================
        // Khi người chơi click Berry, ưu tiên xử lý nhiệm vụ trước.
        // Nếu đang ở bước nói chuyện (TASK_30_0) thì TaskService sẽ tự hoàn thành bước 0
        // và bắt đầu trạng thái "cõng Berry" (flag bag).
        boolean progressed = TaskService.gI().checkDoneTaskTalkNpc(player, this);
        if (progressed) {
            // Gợi ý cho người chơi biết cần làm gì tiếp theo
            Service.gI().sendThongBao(player, "Hãy đưa Berry về Đảo Kame (map 5) gặp Quy Lão để báo cáo!");
            return;
        }
        // ===================== END TASK 30 - BERRY =====================

        // Không nằm trong bước nhiệm vụ cần xử lý -> hiện menu thông thường
        if (player.playerTask != null && player.playerTask.taskMain != null
                && player.playerTask.taskMain.id == 30) {
            // Nếu người chơi đang làm task 30 nhưng không phải bước 0 (đã cõng xong),
            // Berry vẫn có thể nhắc lại mục tiêu.
            int idx = player.playerTask.taskMain.index;
            if (idx == 1 || idx == 2) {
                this.createOtherMenu(player, ConstNpc.BASE_MENU,
                        "Nhanh đưa ta về gặp Quy Lão (map 5)!",
                        "OK");
                return;
            }
        }

        this.createOtherMenu(player, ConstNpc.BASE_MENU,
                "Ta đang cần sự giúp đỡ...",
                "OK");
    }

    @Override
    public void confirmMenu(Player player, int select) {
        // NPC này chủ yếu dùng để trigger nhiệm vụ, không cần confirm menu đặc biệt.
    }
}
