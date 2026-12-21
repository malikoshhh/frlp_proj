(ns messenger.client.state
  (:require [clojure.string :as str]))

(def notices-limit 30)

(def initial
  {:status :offline
   :nick nil
   :error nil
   :leaving? false
   :online []
   :rooms []
   :joined {}
   :current nil
   :notices []})

(defn ->key [s]
  (some-> s str/lower-case))

(defn me? [state nick]
  (= (->key nick) (->key (:nick state))))

(defn- notice [state type text]
  (update state :notices #(vec (take-last notices-limit (conj % {:type type :text text})))))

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

(defn- on-ok [state text]
  (let [login (re-matches #"привет, (\S+)" text)
        again (re-matches #"вы уже в комнате (\S+)" text)]
    (cond
      (and login (not= :online (:status state)))
      (assoc state :status :online :nick (second login) :error nil)

      again (-> (enter state (second again))
                (notice :ok text))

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
    state))
