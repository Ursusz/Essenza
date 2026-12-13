package ro.unibuc.essenza.scan.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import ro.unibuc.essenza.common.config.WarmupProperties;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.lambda.model.InvocationType;
import software.amazon.awssdk.services.lambda.model.InvokeRequest;
import software.amazon.awssdk.services.lambda.model.InvokeResponse;
import software.amazon.awssdk.services.lambda.model.ResourceNotFoundException;

class ScanProcessorWarmupTest {

    private final LambdaClient lambda = mock(LambdaClient.class);

    @Test
    @SuppressWarnings("unchecked")
    void invokesTheFunctionAsynchronouslyWithTheWarmupPayload() {
        ArgumentCaptor<Consumer<InvokeRequest.Builder>> request = ArgumentCaptor.forClass(Consumer.class);
        when(lambda.invoke(any(Consumer.class))).thenReturn(InvokeResponse.builder().statusCode(202).build());

        boolean sent = new ScanProcessorWarmup(lambda, new WarmupProperties(true, "scan-processor")).warmUp();

        assertThat(sent).isTrue();
        verify(lambda).invoke(request.capture());
        InvokeRequest.Builder builder = InvokeRequest.builder();
        request.getValue().accept(builder);
        InvokeRequest built = builder.build();
        assertThat(built.functionName()).isEqualTo("scan-processor");
        assertThat(built.invocationType()).isEqualTo(InvocationType.EVENT);
        assertThat(built.payload().asUtf8String()).isEqualTo(ScanProcessorWarmup.PAYLOAD);
    }

    @Test
    @SuppressWarnings("unchecked")
    void aMissingFunctionDoesNotStopTheApi() {
        when(lambda.invoke(any(Consumer.class)))
                .thenThrow(ResourceNotFoundException.builder().message("Function not found").build());

        assertThat(new ScanProcessorWarmup(lambda, new WarmupProperties(true, "scan-processor")).warmUp()).isFalse();
    }

    @Test
    @SuppressWarnings("unchecked")
    void retriesUntilTheFunctionExists() {
        when(lambda.invoke(any(Consumer.class)))
                .thenThrow(ResourceNotFoundException.builder().message("Function not found").build())
                .thenReturn(InvokeResponse.builder().statusCode(202).build());

        boolean sent = new ScanProcessorWarmup(lambda, new WarmupProperties(true, "scan-processor"))
                .warmUp(3, Duration.ZERO);

        assertThat(sent).isTrue();
        verify(lambda, times(2)).invoke(any(Consumer.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void runsOnStartupOnlyWhenEnabled() {
        when(lambda.invoke(any(Consumer.class))).thenReturn(InvokeResponse.builder().statusCode(202).build());

        new ScanProcessorWarmup(lambda, new WarmupProperties(true, "scan-processor")).onReady();
        verify(lambda, timeout(2000)).invoke(any(Consumer.class));

        LambdaClient unused = mock(LambdaClient.class);
        new ScanProcessorWarmup(unused, new WarmupProperties(false, "scan-processor")).onReady();
        verifyNoInteractions(unused);
    }
}
