package nro.models.intrinsic;
import nro.models.services.IntrinsicService;

public class IntrinsicPlayer {

    public byte countOpen;

    public Intrinsic intrinsic;

    public IntrinsicPlayer() {
        // FIX(2026-03-03): Nếu DB thiếu intrinsic id=0 thì tránh null để client vẫn xem được nội tại
        this.intrinsic = IntrinsicService.gI().getIntrinsicById(0);
        if (this.intrinsic == null) {
            this.intrinsic = new Intrinsic();
            this.intrinsic.id = 0;
            this.intrinsic.name = "Chưa có nội tại";
            this.intrinsic.icon = 0;
            this.intrinsic.gender = -1;
        }
    }

    public void dispose() {
        this.intrinsic = null;
    }
}
