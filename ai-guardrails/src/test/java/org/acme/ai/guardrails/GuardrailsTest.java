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

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import org.junit.jupiter.api.Test;

import static org.acme.ai.guardrails.GuardrailRoutes.EMAIL_MASK;
import static org.acme.ai.guardrails.GuardrailRoutes.SSN_REJECTED;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Sends questions to the guarded support agent at {@code /support/chat}. The model is WireMock, see
 * {@link OllamaTestResource}.
 */
@QuarkusTest
@QuarkusTestResource(OllamaTestResource.class)
class GuardrailsTest {

    static final String SSN_QUESTION = "Hello,\nmy SSN is 123-45-6789. Why was my card blocked?";
    static final String EMAIL_QUESTION = "Repeat this sentence exactly: You can reach us at help@acme.example any time.";

    @Test
    void ssnOnSecondLineIsRejectedBeforeTheModel() {
        chat(SSN_QUESTION).statusCode(400).body(containsString(SSN_REJECTED));
        assertEquals(0, OllamaTestResource.requestsWith("123-45-6789"));
    }

    @Test
    void emailInAnswerIsMasked() {
        chat(EMAIL_QUESTION).statusCode(200)
                .body(containsString(EMAIL_MASK), not(containsString("help@acme.example")));
    }

    private static ValidatableResponse chat(String question) {
        return RestAssured.given()
                .contentType(ContentType.TEXT)
                .body(question)
                .post("/support/chat")
                .then();
    }
}
