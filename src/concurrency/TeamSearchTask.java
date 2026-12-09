package concurrency;

import exceptions.RescueSystemException;
import model.RescueTeam;
import service.IncidentManager;

import java.util.List;
import java.util.concurrent.Callable;

public class TeamSearchTask implements Callable<List<RescueTeam>> {
    private final IncidentManager manager;
    private final String incidentId;

    public TeamSearchTask(IncidentManager manager, String incidentId) {
        this.manager = manager;
        this.incidentId = incidentId;
    }

    @Override
    public List<RescueTeam> call() throws RescueSystemException {
        List<RescueTeam> teams = manager.findSuitableTeams(incidentId);
        System.out.println("  [" + Thread.currentThread().getName() + "] " + incidentId + ": "
                + teams.size() + " suitable team(s) found");
        return teams;
    }
}
