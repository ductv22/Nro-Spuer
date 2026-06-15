package nro.models.player;

import lombok.Getter;
import lombok.Setter;

/**
 * @author By Đức Đẹp Trai
 */
@Setter
@Getter
public class PlayerEvent {
    private int eventPoint;
    private Player player;
    public int luotNhanNgocMienPhi = 1;
    public int luotNhanCapsuleBang = 1;

    public PlayerEvent(Player player) {
        this.player = player;
    }

    public void addEventPoint(int num) {
        eventPoint += num;
        if (eventPoint < 0) eventPoint = 0; // ✅ an toàn
    }

    public void subEventPoint(int num) {
        eventPoint -= num;
        if (eventPoint < 0) eventPoint = 0; // ✅ an toàn
    }

    // ✅ FIX: RẤT NHIỀU boss đang gọi setEventPoint(diem) để "cộng điểm"
    // Trước đây Lombok tạo setter = GHI ĐÈ -> làm mất điểm sự kiện.
    // Giờ đổi nghĩa: setEventPoint(diem) sẽ cộng dồn như add.
    public void setEventPoint(int diem) {
        addEventPoint(diem);
    }

    // ✅ FIX: Dùng riêng cho LOAD từ DB (set đúng giá trị tuyệt đối)
    public void setEventPointValue(int value) {
        this.eventPoint = Math.max(0, value);
    }

    public void update() {

    }
}