/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.acme.ai.guardrails;

import java.util.Arrays;
import java.util.Map;

import com.github.tomakehurst.wiremock.WireMockServer;
import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.output.Slf4jLogConsumer;
import org.testcontainers.ollama.OllamaContainer;

import static java.lang.String.format;
import static java.lang.System.currentTimeMillis;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.eclipse.microprofile.config.ConfigProvider.getConfig;

/**
 * Puts a WireMock server in front of the model, so the tests can count the requests the model got. In the
 * {@code container} and {@code record} modes, an exported {@code OLLAMA_BASE_URL} replaces the Ollama container.
 */
public class OllamaTestResource implements QuarkusTestResourceLifecycleManager {

    private static final Logger LOG = LoggerFactory.getLogger(OllamaTestResource.class);

    private static final String OLLAMA_IMAGE = "ollama/ollama:0.24.0";
    private static final int OLLAMA_SERVER_PORT = 11434;

    private static final String MODE_MOCK = "mock";
    private static final String MODE_RECORDING = "record";
    private static final String MODE_CONTAINER = "container";

    private static WireMockServer wireMock;
    private OllamaContainer ollamaContainer;

    /**
     * The testMode value could be defined, for instance by invoking: mvn clean test -DtestMode=mock.
     *
     * With the default value "mock", the LLM is faked based on the last recorded run.
     * With the value "record", tests are run against a containerized LLM while the HTTP interactions are recorded.
     * With the value "container" tests are run against a containerized LLM without recording.
     * With any other value, an IllegalArgumentException is thrown.
     */
    private boolean isRecordingMode;

    @Override
    public Map<String, String> start() {
        try {
            // Check the test running mode
            String testMode = System.getProperty("testMode", MODE_MOCK);
            boolean isMockMode = MODE_MOCK.equals(testMode);
            isRecordingMode = MODE_RECORDING.equals(testMode);
            if (!isMockMode && !isRecordingMode && !MODE_CONTAINER.equals(testMode)) {
                throw new IllegalArgumentException(
                        "testMode value should be one of " + Arrays.asList(MODE_MOCK, MODE_RECORDING, MODE_CONTAINER));
            }

            // The stub mappings are read from, and recorded to, src/test/resources/mappings
            wireMock = new WireMockServer(wireMockConfig().dynamicPort());
            wireMock.start();

            String ollamaBaseUrl = System.getenv("OLLAMA_BASE_URL");
            String ollamaUrl;
            if (isMockMode) {
                LOG.info("Starting a fake Ollama server backed by wiremock");
                ollamaUrl = null;
            } else if (ollamaBaseUrl != null && !ollamaBaseUrl.isBlank()) {
                LOG.info("Using the Ollama server at {}", ollamaBaseUrl);
                // The OpenAI compatible API of Ollama
                ollamaUrl = ollamaBaseUrl + "/v1";
            } else {
                LOG.info("Starting an Ollama server backed by testcontainers");
                ollamaContainer = new OllamaContainer(OLLAMA_IMAGE)
                        .withLogConsumer(new Slf4jLogConsumer(LOG).withPrefix("ollama"));
                ollamaContainer.start();

                String ollamaModelId = getConfig().getValue("camel.component.langchain4j-agent.model-name", String.class);

                ExecResult result = ollamaContainer.execInContainer("ollama", "pull", ollamaModelId);
                long pullBegin = currentTimeMillis();
                while ((currentTimeMillis() - pullBegin < 10000)
                        && (result.getStderr() == null || !result.getStderr().contains("success"))) {
                    LOG.info("Will retry ollama pull after sleeping 250ms");

                    Thread.sleep(250);

                    result = ollamaContainer.execInContainer("ollama", "pull", ollamaModelId);
                }

                // The OpenAI compatible API of Ollama
                ollamaUrl = format("http://%s:%s/v1", ollamaContainer.getHost(),
                        ollamaContainer.getMappedPort(OLLAMA_SERVER_PORT));
            }

            if (ollamaUrl != null) {
                if (isRecordingMode) {
                    LOG.info("Recording interactions with the Ollama server at {}", ollamaUrl);
                    wireMock.resetMappings();
                    wireMock.startRecording(ollamaUrl);
                } else {
                    // Pass all requests on to Ollama, before the stub mappings
                    wireMock.stubFor(any(anyUrl()).atPriority(1).willReturn(aResponse().proxiedFrom(ollamaUrl)));
                }
            }

            return Map.of("camel.component.langchain4j-agent.base-url", wireMock.baseUrl());
        } catch (Exception ex) {
            throw new RuntimeException("An issue occurred while starting ollama container", ex);
        }
    }

    @Override
    public void stop() {
        try {
            if (ollamaContainer != null) {
                ollamaContainer.stop();
            }
        } catch (Exception ex) {
            LOG.error("An issue occurred while stopping ollama container", ex);
        }

        if (wireMock != null) {
            if (isRecordingMode) {
                wireMock.stopRecording();
                wireMock.saveMappings();
            }
            wireMock.stop();
        }
    }

    /**
     * The number of requests sent to the model with the given text in their body.
     */
    static long requestsWith(String text) {
        return wireMock.getAllServeEvents().stream()
                .filter(event -> event.getRequest().getBodyAsString().contains(text))
                .count();
    }
}
