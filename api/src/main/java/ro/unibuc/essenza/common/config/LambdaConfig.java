package ro.unibuc.essenza.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.lambda.LambdaClient;

/** Lambda client against Floci, with the same endpoint and credentials as S3 (AwsConfig). */
@Configuration
public class LambdaConfig {

    @Bean(destroyMethod = "close")
    public LambdaClient lambdaClient(EssenzaProperties properties) {
        EssenzaProperties.Aws aws = properties.aws();
        return LambdaClient.builder()
                .endpointOverride(aws.endpoint())
                .region(Region.of(aws.region()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(aws.accessKeyId(), aws.secretAccessKey())))
                .httpClient(UrlConnectionHttpClient.create())
                .build();
    }
}
