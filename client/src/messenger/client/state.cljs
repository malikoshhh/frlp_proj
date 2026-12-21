(ns messenger.client.state
  (:require [clojure.string :as str]
            [messenger.client.commands :as commands]))

(def notices-limit 30)
(def messages-limit 200)

(def initial
  {:status :offline
   :nick nil
   :error nil
   :leaving? false
   :online []
   :rooms []
   :joined {}
   :current nil
   :history {}
   :dialogs {}
   :notices []})

(defn ->key [s]
  (some-> s str/lower-case))

(defn me? [state nick]
  (= (->key nick) (->key (:nick state))))

(defn- notice [state type text]
  (update state :notices #(vec (take-last notices-limit (conj % {:type type :text text})))))

(defn- append [msgs msg]
  (vec (take-last messages-limit (conj (or msgs []) msg))))

(defn- message [from text]
  {:from from :text text})

(defn- room [room-name]
  {:name room-name :members #{} :messages []})

(defn- joined? [state rk]
  (contains? (:joined state) rk))

(defn- enter [state room-name]
  (let [rk (->key room-name)]
    (-> state
        (update-in [:joined rk] #(or % (room room-name)))
        (assoc :current rk))))

(defn- on-join [state room-name nick]
  (let [rk (->key room-name)]
    (cond
      (me? state nick) (-> (enter state room-name)
                           (update-in [:joined rk :members] conj nick))
      (joined? state rk) (update-in state [:joined rk :members] conj nick)
      :else state)))

(defn- on-leave [state room-name nick]
  (let [rk (->key room-name)]
    (cond
      (me? state nick) (cond-> (update state :joined dissoc rk)
                         (= rk (:current state)) (assoc :current nil))
      (joined? state rk) (update-in state [:joined rk :members] disj nick)
      :else state)))

(defn- on-users [state room-name nicks]
  (let [rk (->key room-name)]
    (cond-> state
      (joined? state rk) (assoc-in [:joined rk :members] (set nicks)))))

(defn- on-msg [state room-name from text]
  (let [rk (->key room-name)]
    (cond-> state
      (joined? state rk) (update-in [:joined rk :messages] append (message from text)))))

(defn- on-hist [state room-name from text]
  (update-in state [:history (->key room-name)] append (message from text)))

(defn- flush-history [state]
  (-> (reduce (fn [s [rk msgs]]
                (cond-> s (joined? s rk) (assoc-in [:joined rk :messages] msgs)))
              state
              (:history state))
      (assoc :history {})))

(defn- open-dialog [state nick]
  (update-in state [:dialogs (->key nick)] #(or % {:nick nick :messages []})))

(defn- on-pm [state from to text]
  (let [peer (if (me? state from) to from)]
    (-> (open-dialog state peer)
        (update-in [:dialogs (->key peer) :messages] append (message from text)))))

(defn- on-ok [state text]
  (let [login (re-matches #"привет, (\S+)" text)
        again (re-matches #"вы уже в комнате (\S+)" text)]
    (cond
      (and login (not= :online (:status state)))
      (assoc state :status :online :nick (second login) :error nil)

      again (-> (enter state (second again))
                (notice :ok text))

      (re-matches #"сообщений: \d+" text) (flush-history state)

      :else (notice state :ok text))))

(defn- on-err [state text]
  (if (= :online (:status state))
    (notice state :err text)
    (assoc state :error text)))

(defn- on-closed [{:keys [status leaving?]}]
  (assoc initial :error (cond
                          leaving? nil
                          (= :connecting status) "сервер недоступен"
                          (= :offline status) nil
                          :else "соединение потеряно")))

(defn apply-event [state [type & args]]
  (case type
    :connecting (assoc state :status :connecting :error nil)
    :connected (assoc state :status :connected)
    :closed (on-closed state)
    :logout (assoc state :leaving? true)
    :ok (on-ok state (first args))
    :err (on-err state (first args))
    :online (assoc state :online (vec (first args)))
    :rooms (assoc state :rooms (vec (first args)))
    :join (apply on-join state args)
    :leave (apply on-leave state args)
    :users (apply on-users state args)
    :msg (apply on-msg state args)
    :hist (apply on-hist state args)
    :pm (apply on-pm state args)
    :open-dialog (open-dialog state (first args))
    state))

(defn requests [state [type & args]]
  (case type
    :ok (let [text (first args)]
          (cond
            (re-matches #"привет, \S+" text) [commands/rooms commands/online]
            (re-matches #"вы уже в комнате \S+" text) [commands/who commands/history]
            :else []))
    :join (if (me? state (second args))
            [commands/who commands/history commands/rooms]
            [])
    []))
