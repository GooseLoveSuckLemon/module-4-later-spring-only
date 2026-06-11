package ru.practicum;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import ru.practicum.item.ItemRetrieverException;
import ru.practicum.item.UrlMetaDataRetrieverImpl;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UrlMetaDataRetrieverImplTest {

    @Mock
    private HttpClient mockHttpClient;

    private UrlMetaDataRetrieverImpl retriever;

    @BeforeEach
    void setUp() throws Exception {
        retriever = new UrlMetaDataRetrieverImpl(120);
        ReflectionTestUtils.setField(retriever, "client", mockHttpClient);
    }

    @Test
    void retrieve_ShouldThrowException_WhenMalformedUrl() {
        String malformedUrl = "not a valid url";

        assertThatThrownBy(() -> retriever.retrieve(malformedUrl))
                .isInstanceOf(ItemRetrieverException.class)
                .hasMessageContaining("The URL is malformed");

        verifyNoInteractions(mockHttpClient);
    }

    @Test
    void retrieve_ShouldHandleIOException() throws Exception {
        String url = "https://example.com";

        when(mockHttpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenThrow(new IOException("Connection failed"));

        assertThatThrownBy(() -> retriever.retrieve(url))
                .isInstanceOf(ItemRetrieverException.class)
                .hasMessageContaining("Cannot retrieve data");
    }

    @Test
    void retrieve_ShouldHandleInterruptedException() throws Exception {
        String url = "https://example.com";

        when(mockHttpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenThrow(new InterruptedException("Thread interrupted"));

        assertThatThrownBy(() -> retriever.retrieve(url))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("thread was interrupted");
    }
}