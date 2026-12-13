package ro.unibuc.essenza.gamification.controller;

import java.time.Clock;
import java.time.YearMonth;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ro.unibuc.essenza.common.config.EssenzaProperties;
import ro.unibuc.essenza.gamification.service.InfluencerService;

/** Runs the monthly influencer job on demand; without a month it ranks the current one (for the demo). */
@RestController
@RequestMapping("/admin/influencers")
public class AdminInfluencerController {

    private final InfluencerService influencers;
    private final EssenzaProperties properties;
    private final Clock clock;

    public AdminInfluencerController(InfluencerService influencers, EssenzaProperties properties, Clock clock) {
        this.influencers = influencers;
        this.properties = properties;
        this.clock = clock;
    }

    @PostMapping("/run")
    public InfluencerService.Result run(@RequestParam(required = false) YearMonth month) {
        return influencers.run(month != null ? month : YearMonth.now(clock.withZone(properties.timezone())));
    }
}
