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
package org.apache.catalina.connector;

import javax.servlet.ServletContext;

import org.junit.Assert;
import org.junit.BeforeClass;
import org.junit.Test;

import org.apache.catalina.Context;
import org.apache.catalina.mapper.MappingData;
import org.easymock.EasyMock;

public class TestRequestGetContextPath {

    /*
     * The connector decodes encoded solidus if UDecoder.ALLOW_ENCODED_SLASH is set and accepts the backslash that
     * results from decoding an encoded reverse solidus (treating it as a solidus) if CoyoteAdapter.ALLOW_BACKSLASH is
     * set. These are JVM wide settings that are read when the classes are loaded so they apply to the entire test
     * class.
     */
    @BeforeClass
    public static void setup() {
        System.setProperty("org.apache.tomcat.util.buf.UDecoder.ALLOW_ENCODED_SLASH", "true");
        System.setProperty("org.apache.catalina.connector.CoyoteAdapter.ALLOW_BACKSLASH", "true");
    }


    @Test
    public void testGetContextPathRoot() {
        doTestGetContextPath("", "/foo/bar", "");
    }


    @Test
    public void testGetContextPathSimple() {
        doTestGetContextPath("/examples", "/examples/async/async0", "/examples");
    }


    @Test
    public void testGetContextPathNoServletPath() {
        doTestGetContextPath("/examples", "/examples", "/examples");
    }


    @Test
    public void testGetContextPathMultiSegment() {
        doTestGetContextPath("/a/b", "/a/b/c/d", "/a/b");
    }


    @Test
    public void testGetContextPathPathParameters() {
        doTestGetContextPath("/examples", "/examples;a=b/async/async0", "/examples;a=b");
    }


    @Test
    public void testGetContextPathEncoded() {
        doTestGetContextPath("/ex amples", "/ex%20amples/async/async0", "/ex%20amples");
    }


    @Test
    public void testGetContextPathMultipleSlashes() {
        doTestGetContextPath("/examples", "/examples//async/async0", "/examples");
    }


    /*
     * The context path is reached via a path that is normalized by the container.
     */
    @Test
    public void testGetContextPathLeadingDotSegments() {
        doTestGetContextPath("/examples", "/a/b/../../examples/async/async0", "/a/b/../../examples");
    }


    /*
     * The first candidate that matches is followed by '..' so the context path must be longer. If it isn't, the
     * remainder of the URI is not within the context.
     */
    @Test
    public void testGetContextPathDotSegmentsAfterContext() {
        doTestGetContextPath("/examples", "/examples/../examples/async/async0", "/examples/../examples");
    }


    @Test
    public void testGetContextPathDotSegmentsAfterContextRepeated() {
        doTestGetContextPath("/examples", "/examples/../examples/../examples/async/async0",
                "/examples/../examples/../examples");
    }


    @Test
    public void testGetContextPathEncodedDotSegmentsAfterContext() {
        doTestGetContextPath("/examples", "/examples/%2e%2e/examples/async/async0",
                "/examples/%2e%2e/examples");
        doTestGetContextPath("/examples", "/examples/.%2E/examples/async/async0", "/examples/.%2E/examples");
    }


    @Test
    public void testGetContextPathDotSegmentsWithPathParameterAfterContext() {
        doTestGetContextPath("/examples", "/examples/..;x=y/examples/async/async0",
                "/examples/..;x=y/examples");
    }


    @Test
    public void testGetContextPathMultiSegmentDotSegmentsAfterContext() {
        doTestGetContextPath("/a/b", "/a/b/../b/c/d", "/a/b/../b");
    }


    /*
     * The dot segments that climb out of the context do not immediately follow the first match for the context path.
     */
    @Test
    public void testGetContextPathDotSegmentsLaterClimbOutOfContext() {
        doTestGetContextPath("/examples", "/examples/a/../../examples/async/async0",
                "/examples/a/../../examples");
        doTestGetContextPath("/examples", "/examples/a/b/c/../../../../examples/async/async0",
                "/examples/a/b/c/../../../../examples");
        doTestGetContextPath("/examples", "/examples/a/b/c/../../../../examples/a/../b",
                "/examples/a/b/c/../../../../examples");
    }


    /*
     * Enough dot segments to reach the context path but not to climb out of the context.
     */
    @Test
    public void testGetContextPathDotSegmentsReturnToContext() {
        doTestGetContextPath("/examples", "/examples/a/b/c/../../..", "/examples");
        doTestGetContextPath("/examples", "/examples/a/b/c/../../../d", "/examples");
    }


    /*
     * Dot segments that are within the servlet path / path info (do not climb out of the context) are not part of the
     * context path.
     */
    @Test
    public void testGetContextPathDotSegmentsWithinContext() {
        doTestGetContextPath("/examples", "/examples/foo/../bar", "/examples");
        doTestGetContextPath("/examples", "/examples/./bar", "/examples");
    }


    /*
     * If there is no longer candidate that matches, the first match is used rather than failing.
     */
    @Test
    public void testGetContextPathDotSegmentsNoLongerMatch() {
        doTestGetContextPath("/examples", "/examples/../x", "/examples");
        doTestGetContextPath("/examples", "/examples/..", "/examples");
        // More dot segments than there are segments (the request would be rejected before this point)
        doTestGetContextPath("/examples", "/examples/a/b/c/../../../../..", "/examples");
    }


    /*
     * Encoded solidus and reverse solidus. The connector decodes them (see setup()) so they are separators and the
     * remainder does leave the context.
     */
    @Test
    public void testGetContextPathEncodedSolidusDecode() {
        doTestGetContextPath("/test", "/test/a%2f..%2f..%2ftest/target", "/test/a%2f..%2f..%2ftest");
    }


    @Test
    public void testGetContextPathEncodedReverseSolidusDecode() {
        doTestGetContextPath("/test", "/test/a%5c..%5c..%5ctest/target", "/test/a%5c..%5c..%5ctest");
    }


    @Test
    public void testGetContextPathEncodedSolidusDecodeCandidates() {
        // test%2fx is test/x so /test/../test%2fx/.. does return to /test
        doTestGetContextPath("/test", "/test/../test%2fx/../test/target", "/test/../test");
    }


    @Test
    public void testGetContextPathEncodedReverseSolidusDecodeCandidates() {
        // The encoded reverse solidus is a separator so the context path ends at the first one that follows /test/../test
        doTestGetContextPath("/test", "/test/../test%5cx/../test/target", "/test/../test");
    }


    /*
     * As the connector decodes encoded solidus and encoded reverse solidus they are path separators so the context
     * path may end at one.
     */
    @Test
    public void testGetContextPathContextPathEndsAtEncodedSolidus() {
        doTestGetContextPath("/test", "/test%2fx/target", "/test");
        doTestGetContextPath("/test", "/test%5cx/target", "/test");
    }


    @Test
    public void testGetContextPathContextPathContainsEncodedSolidus() {
        doTestGetContextPath("/a/b", "/a%2fb/target", "/a%2fb");
        doTestGetContextPath("/a/b", "/a%5cb/target", "/a%5cb");
        doTestGetContextPath("/a/b/c", "/a%2fb%5cc/target", "/a%2fb%5cc");
    }


    /*
     * Path parameters are removed before the URI is decoded so an encoded solidus or reverse solidus within a path
     * parameter is not a separator.
     */
    @Test
    public void testGetContextPathEncodedSeparatorInPathParameter() {
        doTestGetContextPath("/test", "/test;v=%5cignored/target", "/test;v=%5cignored");
        doTestGetContextPath("/test", "/test;v=%2fignored/target", "/test;v=%2fignored");
        doTestGetContextPath("/test", "/test;a=%2f;b=%5c/target", "/test;a=%2f;b=%5c");
        doTestGetContextPath("/a/b", "/a;x=%2f/b;y=%5c/c", "/a;x=%2f/b;y=%5c");
    }


    @Test
    public void testGetContextPathEncodedSeparatorInPathParameterAfterContext() {
        doTestGetContextPath("/test", "/test/target;v=%2fx", "/test");
        doTestGetContextPath("/test", "/test/..;v=%2f/test/target", "/test/..;v=%2f/test");
    }


    @Test
    public void testGetContextPathPathParameterToEndOfUri() {
        doTestGetContextPath("/test", "/test;v=%2f", "/test;v=%2f");
    }


    @Test(timeout = 10000)
    public void testGetContextPathManySlashes() {
        StringBuilder sb = new StringBuilder("/examples");
        for (int i = 0; i < 100000; i++) {
            sb.append('/');
        }
        sb.append("async/async0");
        doTestGetContextPath("/examples", sb.toString(), "/examples");
    }


    private static void doTestGetContextPath(String canonicalContextPath, String requestUri, String expected) {
        ServletContext servletContext = EasyMock.createMock(ServletContext.class);
        EasyMock.expect(servletContext.getContextPath()).andStubReturn(canonicalContextPath);
        Context context = EasyMock.createMock(Context.class);
        EasyMock.expect(Boolean.valueOf(context.getAllowMultipleLeadingForwardSlashInPath())).andStubReturn(
                Boolean.FALSE);
        EasyMock.expect(context.getServletContext()).andStubReturn(servletContext);
        EasyMock.replay(servletContext, context);

        org.apache.coyote.Request coyoteRequest = new org.apache.coyote.Request();
        coyoteRequest.requestURI().setString(requestUri);

        Request request = new Request(new Connector());
        request.setCoyoteRequest(coyoteRequest);
        MappingData mappingData = request.getMappingData();
        mappingData.context = context;
        mappingData.contextSlashCount = (int) canonicalContextPath.chars().filter(c -> c == '/').count();

        Assert.assertEquals(requestUri, expected, request.getContextPath());
    }

}
