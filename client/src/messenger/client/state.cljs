(ns messenger.client.state
  (:require [clojure.string :as str]))

(def notices-limit 30)

(def initial
  {:status :offline
   :nick nil
   :error nil
   :leaving? false
   :notices []})

(defn ->key [s]
  (some-> s str/lower-case))

(defn me? [state nick]
  (= (->key nick) (->key (:nick state))))

(defn- notice [state type text]
  (update state :notices #(vec (take-last notices-limit (conj % {:type type :text text})))))

(defn- on-ok [state text]
  (let [login (re-matches #"привет, (\S+)" text)]
    (cond
      (and login (not= :online (:status state)))
      (assoc state :status :online :nick (second login) :error nil)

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
    state))
