package nro.models.Bot;

import java.util.Random;
import java.util.ArrayList;
import java.util.List;
import nro.models.item.Item;
import nro.models.map.Zone;
import nro.models.map.service.ChangeMapService;
import nro.models.player.Player;
import nro.models.services.PlayerService;
import nro.models.services.ChatGlobalService;
import nro.models.services.ItemService;
import nro.models.services.Service;
import nro.models.services_func.Trade;
import nro.models.database.PlayerDAO;

public class BotGiaoDich {
   public int idItem;
   public int idItTd;
   public int slot;
   
   private long lastimeChat;
   private long lastimeChatTrain;
   private Trade trade;
   
   public Bot bot;
   private Player pl;
   
   public boolean isVndTrade() {
        return this.idItTd <= 0; // 0 hoặc số âm đều coi là VND
    }
   
   public BotGiaoDich(int item , int traodoi , int slot){
        this.idItem = item;
        this.idItTd = traodoi;
        this.slot = slot;
   }
   
   public BotGiaoDich(BotGiaoDich shop){
        this.idItem = shop.idItem;
        this.idItTd = shop.idItTd;
        this.slot = shop.slot;
   }
   
   public void update(){
       this.mapL();
       this.chat();
   }
   
   public String getChat() {
    Item itSell = ItemService.gI().createNewItem((short) this.idItem);

    String mapName = (this.bot != null && this.bot.zone != null && this.bot.zone.map != null)
            ? this.bot.zone.map.mapName : "Map";
    int zoneId = (this.bot != null && this.bot.zone != null) ? this.bot.zone.zoneId : 0;

    if (isVndTrade()) {
        // ✅ VND mode: không tạo item idItTd (tránh dính item id 0)
        return String.format(
                "Bán %s: %d VND/1 (nhập Vàng GD = VND) - %s K%d",
                itSell.template.name, this.slot, mapName, zoneId
        );
    } else {
        Item itPay = ItemService.gI().createNewItem((short) this.idItTd);
        return String.format(
                "Bán %s: %d %s/1 - %s K%d",
                itSell.template.name, this.slot, itPay.template.name, mapName, zoneId
        );
    }
}
   
   public void chat(){
       if (this.lastimeChat < (System.currentTimeMillis() - ((100 + new Random().nextInt(100)) * 1000))){
       ChatGlobalService.gI().chat1(this.bot , this.getChat());
       this.lastimeChat = System.currentTimeMillis();
      }
     if (this.lastimeChatTrain < (System.currentTimeMillis() - ((5 + new Random().nextInt(5)) * 1000))){
      Service.gI().chat(this.bot , getChat());
      this.lastimeChatTrain = System.currentTimeMillis();
     }
   }
   
   
   public void activeTraDe(Player pl){
      trade = new Trade(pl , bot);
      this.pl = pl;
      this.trade.openTabTrade();
   }
  
   public void CheckTraDe(List<Item> itemsTradeFromPlayer, int goldTradeFromPlayer) {
    // chống xử lý nhiều lần trong 1 phiên trade
    if (this.trade != null && this.trade.accept > 0) {
        return;
    }

    if (isVndTrade()) {
        // Người chơi nhập số "vàng giao dịch" -> coi như số VND muốn thanh toán
        int vndPay = goldTradeFromPlayer;
        if (vndPay < this.slot) {
            this.trade.cancelTrade();
            return;
        }

        int quantity = vndPay / this.slot; // số lượng vật phẩm mua
        int cost = quantity * this.slot;   // VND thực trừ (làm tròn xuống)

        if (quantity <= 0 || cost <= 0) {
            this.trade.cancelTrade();
            return;
        }

        // Trừ VND trước khi BOT khoá/accept (không chuyển vàng trong trade)
        if (!PlayerDAO.subvnd(this.pl, cost)) {
            Service.gI().sendThongBao(this.pl, "Bạn không đủ VND để mua!");
            this.trade.cancelTrade();
            return;
        }

        Item it = ItemService.gI().createNewItem((short) this.idItem, quantity);
        this.trade.addItemBot(it);
        if (this.pl == null || this.trade == null || this.pl.getSession() == null) {
            if (this.trade != null) {
                this.trade.cancelTrade();
            }
            return;
        }
        this.trade.lockTran(this.bot);
        this.trade.acceptTrade();
        Service.gI().sendThongBao(this.pl, "Bạn đã mua x" + quantity + " " + it.template.name + " (" + cost + " VND)");
        return;
    }

    // --- Cơ chế cũ: đổi bằng vật phẩm ---
    int slot1 = itemsTradeFromPlayer.stream()
            .filter(it -> it.template.id == this.idItTd && it.quantity >= this.slot)
            .mapToInt(it -> it.quantity)
            .findFirst()
            .orElse(0);

    if (slot1 > 0) {
        active(slot1);
    } else {
        this.trade.cancelTrade();
    }
}
   
   public void active(int sl){
       int sl1 = (int) Math.round((double) sl / this.slot);
       Item it = ItemService.gI().createNewItem((short) this.idItem , sl1);
       this.trade.addItemBot(it);
       if (this.pl == null || this.trade == null || this.pl.getSession() == null) {
           if (this.trade != null) {
               this.trade.cancelTrade();
           }
           return;
       }
       this.trade.lockTran(this.bot);
       this.trade.acceptTrade();
   }
   
   public void mapL(){
      if(this.bot.zone.map.mapId != 84){
          Zone zone = this.bot.getRandomZone(84);
          if(zone != null){
              ChangeMapService.gI().goToMap(this.bot, zone);
              this.bot.zone.load_Me_To_Another(this.bot);
              PlayerService.gI().playerMove(this.bot, 81 + new Random().nextInt(716), 336);
          }
      }
   }
}