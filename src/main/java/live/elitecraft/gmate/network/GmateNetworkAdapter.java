package live.elitecraft.gmate.network;

public interface GmateNetworkAdapter {
    void connect(String username);
    void createPassword(String password);
    void login(String password);
    void createSquad();
    void joinSquadByCode(String code);
    void leaveSquad();
    void toggleReady();
    void inviteFriend(String friendName);
    void selectServer(String serverId);
    void startMatch();
    void stopMatch();
    void sendWorldChat(String message);
    void sendQuickChat(String phrase);
}
