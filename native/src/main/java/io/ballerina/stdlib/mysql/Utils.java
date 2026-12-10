/*
 *  Copyright (c) 2020, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
 *
 *  WSO2 Inc. licenses this file to you under the Apache License,
 *  Version 2.0 (the "License"); you may not use this file except
 *  in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing,
 *  software distributed under the License is distributed on an
 *  "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 *  KIND, either express or implied.  See the License for the
 *  specific language governing permissions and limitations
 *  under the License.
 */
package io.ballerina.stdlib.mysql;

import io.ballerina.runtime.api.utils.StringUtils;
import io.ballerina.runtime.api.values.BDecimal;
import io.ballerina.runtime.api.values.BError;
import io.ballerina.runtime.api.values.BMap;
import io.ballerina.runtime.api.values.BString;
import io.ballerina.stdlib.sql.utils.ErrorGenerator;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static io.ballerina.stdlib.mysql.Constants.Options.ACCESS_TO_PROCEDURE_BODIES;

/**
 * This class includes utility functions.
 *
 * @since 1.2.0
 */
public class Utils {

    private static final Set<String> CLIENT_OWNED_PROPERTIES = Set.of("url", "user", "password", "servername",
            "databasename", "port", "portnumber");

    // A typed option that is given sets its driver property, even when its value leaves the driver default.
    private static final Map<String, BString> TYPED_OPTION_PROPERTIES = Map.of(
            "connecttimeout", Constants.Options.CONNECT_TIMEOUT,
            "sockettimeout", Constants.Options.SOCKET_TIMEOUT);

    /**
     * Checks that no two entries of the `properties` option have names that are equal ignoring case.
     *
     * @param clientOptions the options of the client
     * @return an `sql:ApplicationError`, or `null` when the names are distinct
     */
    public static BError checkPropertyNames(BMap clientOptions) {
        BMap<BString, Object> userProperties = clientOptions.getMapValue(Constants.Options.PROPERTIES);
        if (userProperties == null) {
            return null;
        }
        // Same equivalence as String.equalsIgnoreCase, which filters the entries the client sets itself.
        Map<String, String> names = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (BString name : userProperties.getKeys()) {
            String previous = names.putIfAbsent(name.getValue(), name.getValue());
            if (previous != null) {
                // Either entry would win by map order, which map equality ignores.
                return ErrorGenerator.getSQLApplicationError("The properties entries '" + previous + "' and '"
                        + name.getValue() + "' have names that are equal ignoring case.");
            }
        }
        return null;
    }

    /**
     * Adds the user-given driver properties that the client does not set itself.
     *
     * @param mysqlOptions the options of the client
     * @param options      the driver properties set from the typed options
     */
    public static void addUserProperties(BMap mysqlOptions, BMap<BString, Object> options) {
        BMap<BString, Object> userProperties = mysqlOptions.getMapValue(Constants.Options.PROPERTIES);
        if (userProperties == null) {
            return;
        }
        for (BString name : userProperties.getKeys()) {
            // Property names resolve to data source setters ignoring the case of the first letter, and the
            // driver keeps aliases that differ only in case.
            String lowerCaseName = name.getValue().toLowerCase(Locale.ROOT);
            BString typedOption = TYPED_OPTION_PROPERTIES.get(lowerCaseName);
            boolean setByClient = CLIENT_OWNED_PROPERTIES.contains(lowerCaseName)
                    || (typedOption != null && mysqlOptions.containsKey(typedOption))
                    || Arrays.stream(options.getKeys())
                    .anyMatch(key -> key.getValue().equalsIgnoreCase(name.getValue()));
            if (!setByClient) {
                options.put(name, userProperties.get(name));
            }
        }
    }

    public static void processOptionsMap(BMap mysqlOptions, BMap<BString, Object> options) {
        addSSLOptions(mysqlOptions.getMapValue(Constants.Options.SSL), options);

        long connectTimeout = getTimeout(mysqlOptions.get(Constants.Options.CONNECT_TIMEOUT));
        if (connectTimeout > 0) {
            options.put(Constants.DatabaseProps.CONNECT_TIMEOUT, connectTimeout);
        }

        long socketTimeout = getTimeout(mysqlOptions.get(Constants.Options.SOCKET_TIMEOUT));
        if (socketTimeout > 0) {
            options.put(Constants.DatabaseProps.SOCKET_TIMEOUT, socketTimeout);
        }

        BString serverTimezone = mysqlOptions.getStringValue(Constants.Options.SERVER_TIMEZONE);
        if (serverTimezone != null) {
            options.put(Constants.DatabaseProps.SERVER_TIMEZONE, serverTimezone);
        }

        boolean noAccessToProcedureBodies = mysqlOptions.getBooleanValue(ACCESS_TO_PROCEDURE_BODIES);
        options.put(Constants.DatabaseProps.ACCESS_TO_PROCEDURE_BODIES, noAccessToProcedureBodies);
    }

    public static long getTimeout(Object secondsDecimal) {
        if (secondsDecimal instanceof BDecimal) {
            BDecimal timeoutSec = (BDecimal) secondsDecimal;
            if (timeoutSec.floatValue() > 0) {
                return Double.valueOf(timeoutSec.floatValue() * 1000).longValue();
            }
        }
        return -1;
    }

    public static void addSSLOptions(BMap secureSocket, BMap<BString, Object> options) {
        if (secureSocket != null) {
            BString mode = secureSocket.getStringValue(Constants.SecureSocket.MODE);
            options.put(Constants.DatabaseProps.SSL_MODE, mode);

            BMap clientCertKeystore = secureSocket.getMapValue(Constants.SecureSocket.CLIENT_KEY);
            if (clientCertKeystore != null) {
                options.put(Constants.DatabaseProps.CLIENT_KEYSTORE_URL, StringUtils.fromString(
                        Constants.FILE + clientCertKeystore.getStringValue(
                                Constants.SecureSocket.CryptoKeyStoreRecord.KEY_STORE_RECORD_PATH_FIELD)));
                options.put(Constants.DatabaseProps.CLIENT_KEYSTORE_PASSWORD,
                        clientCertKeystore.getStringValue(
                                Constants.SecureSocket.CryptoKeyStoreRecord.KEY_STORE_RECORD_PASSWORD_FIELD));
                options.put(Constants.DatabaseProps.CLIENT_KEYSTORE_TYPE,
                        Constants.DatabaseProps.KEYSTORE_TYPE_PKCS12);
            }

            BMap trustCertKeystore = secureSocket.getMapValue(Constants.SecureSocket.CLIENT_CERT);
            if (trustCertKeystore != null) {
                options.put(Constants.DatabaseProps.TRUST_KEYSTORE_URL,
                        StringUtils.fromString(Constants.FILE + trustCertKeystore.getStringValue(
                                Constants.SecureSocket.CryptoTrustStoreRecord.TRUST_STORE_RECORD_PATH_FIELD)));
                options.put(Constants.DatabaseProps.TRUST_KEYSTORE_PASSWORD,
                        trustCertKeystore.getStringValue(
                                Constants.SecureSocket.CryptoTrustStoreRecord.TRUST_STORE_RECORD_PASSWORD_FIELD));
                options.put(Constants.DatabaseProps.TRUST_KEYSTORE_TYPE,
                        Constants.DatabaseProps.KEYSTORE_TYPE_PKCS12);
            }

            boolean allowPublicKeyRetrieval = secureSocket.getBooleanValue(
                    Constants.Options.ALLOW_PUBLIC_KEY_RETRIEVAL);
            options.put(Constants.DatabaseProps.ALLOW_PUBLIC_KEY_RETRIEVAL, allowPublicKeyRetrieval);
        }
    }
}
