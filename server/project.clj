(defproject messenger "0.1.0-SNAPSHOT"
  :description "Messenger server: TCP/WebSocket, shared state in Clojure STM"
  :dependencies [[org.clojure/clojure "1.12.0"]
                 [http-kit/http-kit "2.8.0"]]
  :main ^:skip-aot messenger.core
  :target-path "target/%s"
  :profiles {:uberjar {:aot :all}})
