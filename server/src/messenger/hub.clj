(ns messenger.hub
  (:require [messenger.chat :as chat]
            [messenger.commands :as commands]
            [messenger.protocol :as protocol]))

(defn make-hub []
  {:world (chat/make-world)
   :clients (ref {})})

(defn- write-line [sink line]
  ((:write sink) line)
  sink)

(defn- close-sink [sink]
  ((:close sink))
  sink)

(defn connect! [{:keys [clients]} id sink]
  (dosync (alter clients assoc id {:out (agent sink :error-mode :continue) :nick nil})))

(defn- dispatch! [clients id {:keys [reply events close?]}]
  (let [by-nick (into {} (for [[_ c] clients :when (:nick c)]
                           [(chat/->key (:nick c)) (:out c)]))
        self (get-in clients [id :out])]
    (doseq [{:keys [to event]} events
            k to
            :let [out (by-nick k)]
            :when out]
      (send-off out write-line (protocol/event-line event)))
    (doseq [line (protocol/reply-lines reply)]
      (send-off self write-line line))
    (when close?
      (send-off self close-sink))))

(defn- execute [world nick [cmd & args]]
  (case cmd
    :noop {}
    :help {:reply [:ok commands/help-text]}
    :login (if nick
             {:reply [:err (str "вы уже вошли как " nick)]}
             (let [result (chat/login world (first args))]
               (cond-> result
                 (= :ok (first (:reply result))) (assoc :nick (first args)))))
    :logout (assoc (if nick (chat/logout world nick) {:reply [:ok "пока"]}) :close? true)
    :online (chat/online world)
    :rooms (chat/room-list world)
    :create-room (chat/create-room world nick (first args))
    :join-room (chat/join-room world nick (first args))
    :leave-room (chat/leave-room world nick)
    :who (chat/who-in-room world nick)
    :history (chat/room-history world nick)
    :say (chat/say world nick (first args))
    :say-room (let [[room text] args] (chat/say world nick room text))
    :pm (let [[to text] args] (chat/private-message world nick to text))))

(defn handle-line! [{:keys [world clients]} id line]
  (dosync
   (when-let [{:keys [nick]} (get @clients id)]
     (let [result (execute world nick (commands/parse line))]
       (dispatch! @clients id result)
       (cond
         (:close? result) (alter clients dissoc id)
         (:nick result) (alter clients assoc-in [id :nick] (:nick result)))))))

(defn disconnect! [{:keys [world clients]} id]
  (dosync
   (when-let [{:keys [nick]} (get @clients id)]
     (alter clients dissoc id)
     (when nick
       (dispatch! @clients id (dissoc (chat/logout world nick) :reply))))))
