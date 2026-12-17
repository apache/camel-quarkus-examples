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

import dev.langchain4j.guardrail.GuardrailException;
import jakarta.enterprise.context.ApplicationScoped;
import org.apache.camel.Exchange;
import org.apache.camel.builder.RouteBuilder;

import static org.apache.camel.component.ai.guardrail.AiGuardrailConstants.MESSAGE;
import static org.apache.camel.component.ai.guardrail.AiGuardrailConstants.OUTCOME;
import static org.apache.camel.component.ai.guardrail.AiGuardrailConstants.OUTCOME_FAILURE;
import static org.apache.camel.component.ai.guardrail.AiGuardrailConstants.OUTCOME_REWRITE;

/**
 * A support agent guarded by Camel routes. The ai-guardrail routes tagged {@code support} check the question before the
 * model and the answer after it.
 */
@ApplicationScoped
public class GuardrailRoutes extends RouteBuilder {

    public static final String SSN_REJECTED = "SSN is not allowed";
    /** Replaces the e-mail addresses in an answer. */
    public static final String EMAIL_MASK = "[email]";

    @Override
    public void configure() {
        // A text rejected by a guardrail: 400 with the message of the guardrail, never the checked text
        onException(GuardrailException.class)
                .handled(true)
                .setHeader(Exchange.HTTP_RESPONSE_CODE, constant(400))
                .setHeader(Exchange.CONTENT_TYPE, constant("text/plain"))
                .setBody(simple("${exception.message}"));

        // The agent runs the input routes of the tag support on the question, and its output routes on the answer.
        // The chat model is configured in application.properties.
        from("platform-http:/support/chat?httpMethodRestrict=POST")
                .convertBodyTo(String.class)
                .to("langchain4j-agent:support?guardrailTags=support");

        // input: a question with an SSN written as 123-45-6789 is rejected before the model.
        // (?s) lets .* match line breaks too, so an SSN on the second line is found.
        from("ai-guardrail:no-ssn?type=input&tags=support&implicitSuccess=true")
                .filter(body().regex("(?s).*\\b\\d{3}-\\d{2}-\\d{4}\\b.*"))
                .setHeader(OUTCOME, constant(OUTCOME_FAILURE))
                .setHeader(MESSAGE, constant(SSN_REJECTED));

        // output: the e-mail addresses in the answer are masked
        from("ai-guardrail:mask-email?type=output&tags=support")
                .transform(body().regexReplaceAll("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+", EMAIL_MASK))
                .setHeader(OUTCOME, constant(OUTCOME_REWRITE));
    }
}
