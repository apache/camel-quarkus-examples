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
package org.acme.langchain4j.content.retriever;

import java.util.Map;
import java.util.regex.Pattern;

import jakarta.enterprise.context.ApplicationScoped;
import org.apache.camel.builder.RouteBuilder;

import static org.apache.camel.component.langchain4j.core.rag.CamelContentRetrieverConstants.QUERY_PARAMS;

/**
 * The orders retriever, declared as quarkus.camel.langchain4j.retriever.orders in application.properties. The route
 * receives the question as the body and the invocation parameters of the AI service call as the
 * {@code CamelLangChain4jRetrieverParams} exchange property; the rows it returns become the retrieved content, one
 * {@code key: value} block per order.
 */
@ApplicationScoped
public class OrderRoutes extends RouteBuilder {

    public static final String CUSTOMER_ID = "customerId";

    private static final Pattern VALID_CUSTOMER_ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    @Override
    public void configure() {
        from("direct:orders")
                .routeId("orders-retriever")
                // The question is untrusted text: the customer comes only from the invocation parameters set by the
                // application. Without one, fail rather than read every customer's orders.
                .process(exchange -> {
                    Map<?, ?> params = exchange.getProperty(QUERY_PARAMS, Map.class);
                    Object customerId = params == null ? null : params.get(CUSTOMER_ID);
                    if (!(customerId instanceof String id) || !VALID_CUSTOMER_ID.matcher(id).matches()) {
                        throw new IllegalArgumentException("The orders retriever needs a valid customerId parameter");
                    }
                    exchange.getMessage().setHeader(CUSTOMER_ID, id);
                })
                // a bound parameter, never string concatenation; SelectList materializes the rows before the
                // retriever reads them
                .to("sql:SELECT order_id, product, status, ordered_on, expected_on FROM orders"
                        + " WHERE customer_id = :#customerId ORDER BY ordered_on DESC?outputType=SelectList");
    }
}
