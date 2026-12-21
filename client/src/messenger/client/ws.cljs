(ns messenger.client.ws
  (:require [clojure.string :as str]))

(defn connect! [url {:keys [on-open on-line on-close]}]
  (let [ws (js/WebSocket. url)]
    (set! (.-onopen ws) (fn [_] (on-open)))
    (set! (.-onmessage ws) (fn [e]
                             (doseq [line (str/split-lines (str (.-data e)))
                                     :when (not (str/blank? line))]
                               (on-line line))))
    (set! (.-onclose ws) (fn [_] (on-close)))
    ws))

(defn open? [ws]
  (= 1 (some-> ws .-readyState)))

(defn send! [ws line]
  (when (open? ws)
    (.send ws line)))

(defn close! [ws]
  (some-> ws .close))
