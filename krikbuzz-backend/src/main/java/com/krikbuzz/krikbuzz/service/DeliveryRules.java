package com.krikbuzz.krikbuzz.service;

import com.krikbuzz.krikbuzz.dto.scoring.BallRequest;
import com.krikbuzz.krikbuzz.entity.Innings;
import com.krikbuzz.krikbuzz.entity.Player;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

final class DeliveryRules {
    private DeliveryRules() {}

    static Player dismissed(Innings innings, BallRequest request) {
        Long id = request.dismissedPlayerId();
        if (id == null) {
            return null;
        }
        boolean striker = id.equals(innings.getStriker().getId());
        if (!striker && !id.equals(innings.getNonStriker().getId())) {
            throw new ResponseStatusException(BAD_REQUEST, "Dismissed player must be at the crease");
        }
        String type = request.wicketType();
        if (!"RUN_OUT".equals(type)) {
            if (!striker || innings.isFreeHit() || request.noBalls() > 0 || request.runningRuns() != 0) {
                throw new ResponseStatusException(BAD_REQUEST, "Invalid dismissal for this delivery");
            }
            if (request.wides() > 0 && !"STUMPED".equals(type) && !"HIT_WICKET".equals(type)) {
                throw new ResponseStatusException(BAD_REQUEST, "Invalid dismissal on a wide");
            }
        }
        return striker ? innings.getStriker() : innings.getNonStriker();
    }

    static void advance(Innings innings, BallRequest request, Player replacement, boolean overFinished) {
        Player striker = innings.getStriker();
        Player partner = innings.getNonStriker();
        if (replacement != null) {
            if (striker.getId().equals(request.dismissedPlayerId())) {
                striker = replacement;
            } else {
                partner = replacement;
            }
        }
        boolean swap = (request.runningRuns() % 2 == 1) != overFinished;
        innings.setStriker(swap ? partner : striker);
        innings.setNonStriker(swap ? striker : partner);
        innings.setFreeHit(request.noBalls() > 0 || (innings.isFreeHit() && request.wides() > 0));
    }
}
