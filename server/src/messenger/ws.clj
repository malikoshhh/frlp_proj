(ns messenger.ws
  (:require [org.httpkit.server :as http]
            [messenger.hub :as hub]))

(defn- handler [h req]
  (if (:websocket? req)
    (http/as-channel req
      {:on-open (fn [ch]
                  (hub/connect! h ch {:write #(http/send! ch %)
                                      :close #(http/close ch)}))
       :on-receive (fn [ch msg] (hub/handle-line! h ch msg))
       :on-close (fn [ch _] (hub/disconnect! h ch))})
    {:status 400 :body "websocket only"}))

(defn start! [h port]
  (http/run-server #(handler h %) {:port port}))
