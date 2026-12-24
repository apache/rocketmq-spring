/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.apache.rocketmq.spring.support;

import java.util.Arrays;
import java.util.Collections;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyContext;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.ConsumeOrderlyContext;
import org.apache.rocketmq.client.consumer.listener.ConsumeOrderlyStatus;
import org.apache.rocketmq.common.message.MessageExt;
import org.junit.Test;
import org.springframework.context.ApplicationContext;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class ListenerContainerLookupTest {
    private final ApplicationContext context = mock(ApplicationContext.class);
    private final DefaultRocketMQListenerContainer container = new DefaultRocketMQListenerContainer();
    private final DefaultRocketMQListenerContainer target = mock(DefaultRocketMQListenerContainer.class);

    public ListenerContainerLookupTest() {
        container.setApplicationContext(context);
        container.setName("listener");
        when(context.getBean("listener", DefaultRocketMQListenerContainer.class)).thenReturn(target);
    }

    @Test
    public void reuseSpringSingletonAcrossDeliveries() throws Exception {
        when(context.isSingleton("listener")).thenReturn(true);
        MessageExt first = new MessageExt();
        MessageExt second = new MessageExt();
        MessageExt third = new MessageExt();
        assertEquals(ConsumeConcurrentlyStatus.CONSUME_SUCCESS, container.new DefaultMessageListenerConcurrently()
            .consumeMessage(Arrays.asList(first, second), new ConsumeConcurrentlyContext(null)));
        assertEquals(ConsumeOrderlyStatus.SUCCESS, container.new DefaultMessageListenerOrderly()
            .consumeMessage(Collections.singletonList(third), new ConsumeOrderlyContext(null)));

        verify(context).getBean("listener", DefaultRocketMQListenerContainer.class);
        verify(target).handleMessage(first);
        verify(target).handleMessage(second);
        verify(target).handleMessage(third);
    }

    @Test
    public void resolveNonSingletonForEachMessage() throws Exception {
        DefaultRocketMQListenerContainer other = mock(DefaultRocketMQListenerContainer.class);
        when(context.getBean("listener", DefaultRocketMQListenerContainer.class)).thenReturn(target, other);
        MessageExt first = new MessageExt();
        MessageExt second = new MessageExt();
        assertEquals(ConsumeOrderlyStatus.SUCCESS, container.new DefaultMessageListenerOrderly()
            .consumeMessage(Arrays.asList(first, second), new ConsumeOrderlyContext(null)));
        verify(target).handleMessage(first);
        verify(other).handleMessage(second);
    }

    @Test
    public void retryFailedLookup() throws Exception {
        when(context.isSingleton("listener")).thenReturn(true);
        when(context.getBean("listener", DefaultRocketMQListenerContainer.class))
            .thenThrow(new IllegalStateException("not ready")).thenReturn(target);
        DefaultRocketMQListenerContainer.DefaultMessageListenerConcurrently listener =
            container.new DefaultMessageListenerConcurrently();
        MessageExt message = new MessageExt();
        ConsumeConcurrentlyContext consumeContext = new ConsumeConcurrentlyContext(null);
        assertEquals(ConsumeConcurrentlyStatus.RECONSUME_LATER,
            listener.consumeMessage(Collections.singletonList(message), consumeContext));
        assertEquals(ConsumeConcurrentlyStatus.CONSUME_SUCCESS,
            listener.consumeMessage(Collections.singletonList(message), consumeContext));
        verify(target).handleMessage(message);
    }
}
