package ro.unibuc.essenza.catalog.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Bayesian score (design report 3.3): m, the global mean, and C, the weight of the virtual reviews. */
@ConfigurationProperties(prefix = "essenza.rating")
public record RatingProperties(double priorMean, int priorWeight) {
}
