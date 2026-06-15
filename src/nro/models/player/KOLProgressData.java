package nro.models.player;

/**
 *
 * @author By Đức Đẹp Trai
 */
public class KOLProgressData {

    public int kolQuestStage;
    public int kolVIPQuestStage;
    public int destronGas70CompletionCount;
    public int martialArtsTournamentWins;
    public int dailySuperHardQuestCompletionCount;
    public int bossBabyDefeatParticipationCount;
    public long monsterKillCountAutoTrain;
    public int dailyDrop674From1820;
    public long lastResetDailyDrop674From1820;

    public KOLProgressData() {
        this.kolQuestStage = 1;
        this.kolVIPQuestStage = 1;
        this.destronGas70CompletionCount = 0;
        this.martialArtsTournamentWins = 0;
        this.dailySuperHardQuestCompletionCount = 0;
        this.bossBabyDefeatParticipationCount = 0;
        this.monsterKillCountAutoTrain = 0;
        this.dailyDrop674From1820 = 0;
        this.lastResetDailyDrop674From1820 = 0L;
    }
}
