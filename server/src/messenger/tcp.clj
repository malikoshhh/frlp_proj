(ns messenger.tcp
  (:require [messenger.hub :as hub])
  (:import (java.io BufferedReader BufferedWriter IOException InputStreamReader OutputStreamWriter)
           (java.net ServerSocket Socket)))

(defn- serve-client [h ^Socket socket]
  (let [in (BufferedReader. (InputStreamReader. (.getInputStream socket) "UTF-8"))
        out (BufferedWriter. (OutputStreamWriter. (.getOutputStream socket) "UTF-8"))]
    (hub/connect! h socket {:write (fn [line]
                                     (.write out (str line "\n"))
                                     (.flush out))
                            :close #(.close socket)})
    (try
      (loop []
        (when-let [line (.readLine in)]
          (hub/handle-line! h socket line)
          (recur)))
      (catch IOException _)
      (finally
        (hub/disconnect! h socket)
        (.close socket)))))

(defn start! [h port]
  (let [server (ServerSocket. port)]
    (future
      (loop []
        (let [socket (.accept server)]
          (future (serve-client h socket))
          (recur))))
    server))
