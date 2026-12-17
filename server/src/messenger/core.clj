(ns messenger.core
  (:require [messenger.hub :as hub]
            [messenger.tcp :as tcp]
            [messenger.ws :as ws])
  (:gen-class))

(defn -main [& _args]
  (let [h (hub/make-hub)]
    (tcp/start! h 5555)
    (ws/start! h 8080)
    (println "tcp: 5555, websocket: 8080")))
