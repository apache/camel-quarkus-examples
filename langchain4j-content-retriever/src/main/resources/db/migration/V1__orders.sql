--
-- Licensed to the Apache Software Foundation (ASF) under one or more
-- contributor license agreements.  See the NOTICE file distributed with
-- this work for additional information regarding copyright ownership.
-- The ASF licenses this file to You under the Apache License, Version 2.0
-- (the "License"); you may not use this file except in compliance with
-- the License.  You may obtain a copy of the License at
--
--      http://www.apache.org/licenses/LICENSE-2.0
--
-- Unless required by applicable law or agreed to in writing, software
-- distributed under the License is distributed on an "AS IS" BASIS,
-- WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
-- See the License for the specific language governing permissions and
-- limitations under the License.
--

CREATE TABLE orders (
    order_id      VARCHAR(16) PRIMARY KEY,
    customer_id   VARCHAR(64) NOT NULL,
    product       VARCHAR(128) NOT NULL,
    status        VARCHAR(32) NOT NULL,
    ordered_on    DATE NOT NULL,
    expected_on   DATE
);

INSERT INTO orders VALUES ('A-1001', 'c-42', 'Trail running shoes', 'delayed', CURRENT_DATE - 9, CURRENT_DATE - 2);
INSERT INTO orders VALUES ('A-1002', 'c-42', 'Water bottle', 'delivered', CURRENT_DATE - 30, CURRENT_DATE - 25);
INSERT INTO orders VALUES ('B-2001', 'c-7', 'Hiking backpack', 'processing', CURRENT_DATE - 1, CURRENT_DATE + 4);
