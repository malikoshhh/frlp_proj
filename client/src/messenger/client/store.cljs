(ns messenger.client.store
  (:require [reagent.core :as r]
            [messenger.client.commands :as commands]
            [messenger.client.protocol :as protocol]
            [messenger.client.state :as state]
            [messenger.client.ws :as ws]))

(defonce app (r/atom state/initial))
(defonce conn (atom nil))

(defn- url []
  (str "ws://" (or (not-empty js/location.hostname) "localhost") ":8080"))

(defn- event! [event]
  (swap! app state/apply-event event))

(defn send! [line]
  (ws/send! @conn line))

(defn- receive! [line]
  (let [event (protocol/parse line)
        s (event! event)]
    (run! send! (state/requests s event))))

(defn- connect! [on-open]
  (event! [:connecting])
  (reset! conn (ws/connect! (url)
                            {:on-open (fn []
                                        (event! [:connected])
                                        (on-open))
                             :on-line receive!
                             :on-close (fn []
                                         (reset! conn nil)
                                         (event! [:closed]))})))

(defn login! [nick]
  (case (:status @app)
    :connected (send! (commands/login nick))
    :offline (connect! #(send! (commands/login nick)))
    nil))

(defn logout! []
  (event! [:logout])
  (send! commands/logout))

(defn create-room! [room]
  (send! (commands/create-room room)))

(defn select-room! [room]
  (send! (commands/join-room room)))

(defn leave-room! [room]
  (send! (commands/join-room room))
  (send! commands/leave-room))

(defn say! [room text]
  (send! (commands/say room text)))

(defn open-dialog! [nick]
  (event! [:open-dialog nick]))

(defn pm! [nick text]
  (send! (commands/pm nick text)))

(def refresh-ms 5000)

(defn- refresh! []
  (when (= :online (:status @app))
    (send! commands/online)
    (send! commands/rooms)))

(defonce refresher (atom nil))

(defn start! []
  (when-not @refresher
    (reset! refresher (js/setInterval refresh! refresh-ms))))
