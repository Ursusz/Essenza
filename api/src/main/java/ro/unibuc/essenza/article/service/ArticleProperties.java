package ro.unibuc.essenza.article.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "essenza.articles")
public record ArticleProperties(int dailyLimit) {
}
