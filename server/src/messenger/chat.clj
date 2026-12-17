(ns messenger.chat
  (:require [clojure.string :as str]))

(def history-limit 200)

(defn make-world []
  {:users   (ref {})
   :rooms   (ref {})
   :history (ref {})})

(defn ->key [s]
  (some-> s str/lower-case))

(defn valid-name? [s]
  (boolean (and (string? s) (re-matches #"[\p{L}\p{N}_-]{1,20}" s))))

(defn- reply [& xs]
  {:reply (vec xs) :events []})

(defn- err [text]
  (reply :err text))

(def ^:private not-logged-in
  (err "сначала войдите: войти как <ник>"))

(defn- event [to & xs]
  {:to (set to) :event (vec xs)})

(defn- sorted-names [xs]
  (sort-by str/lower-case xs))

(defn- enter [user rk]
  (-> user
      (update :rooms conj rk)
      (assoc :current rk)))

(defn- target-room [user room-name]
  (if room-name (->key room-name) (:current user)))

(defn- append-message [msgs msg]
  (let [msgs (conj (or msgs []) msg)]
    (if (> (count msgs) history-limit)
      (vec (rest msgs))
      msgs)))

(defn- drop-member [{:keys [users rooms]} k rk]
  (let [room (get @rooms rk)
        nick (get-in @users [k :nick])]
    (alter rooms update-in [rk :members] disj k)
    (alter users update k
           (fn [u]
             (cond-> (update u :rooms disj rk)
               (= (:current u) rk) (assoc :current nil))))
    (event (:members room) :leave (:name room) nick)))

(defn login [{:keys [users]} nick]
  (dosync
   (let [k (->key nick)]
     (cond
       (not (valid-name? nick)) (err "ник: одно слово из букв, цифр, _ или -, до 20 символов")
       (contains? @users k) (err (str "ник " nick " уже занят"))
       :else (do (alter users assoc k {:nick nick :rooms #{} :current nil})
                 (reply :ok (str "привет, " nick)))))))

(defn logout [{:keys [users] :as world} nick]
  (dosync
   (let [k (->key nick)
         user (get @users k)
         events (mapv #(drop-member world k %) (:rooms user))]
     (alter users dissoc k)
     {:reply [:ok "пока"] :events events})))

(defn create-room [{:keys [users rooms]} nick room-name]
  (dosync
   (let [k (->key nick)
         rk (->key room-name)
         user (get @users k)]
     (cond
       (nil? user) not-logged-in
       (not (valid-name? room-name)) (err "название комнаты: одно слово из букв, цифр, _ или -, до 20 символов")
       (contains? @rooms rk) (err (str "комната " room-name " уже есть"))
       :else (do (alter rooms assoc rk {:name room-name :owner k :members #{k}})
                 (alter users update k enter rk)
                 {:reply [:ok (str "комната " room-name " создана")]
                  :events [(event [k] :join room-name (:nick user))]})))))

(defn join-room [{:keys [users rooms]} nick room-name]
  (dosync
   (let [k (->key nick)
         rk (->key room-name)
         user (get @users k)
         room (get @rooms rk)]
     (cond
       (nil? user) not-logged-in
       (nil? room) (err (str "нет комнаты " room-name))
       (contains? (:members room) k) (do (alter users assoc-in [k :current] rk)
                                         (reply :ok (str "вы уже в комнате " (:name room))))
       :else (do (alter rooms update-in [rk :members] conj k)
                 (alter users update k enter rk)
                 {:reply [:ok (str "вы в комнате " (:name room))]
                  :events [(event (conj (:members room) k) :join (:name room) (:nick user))]})))))

(defn leave-room
  ([world nick] (leave-room world nick nil))
  ([{:keys [users rooms] :as world} nick room-name]
   (dosync
    (let [k (->key nick)
          user (get @users k)
          rk (target-room user room-name)
          room (get @rooms rk)]
      (cond
        (nil? user) not-logged-in
        (nil? rk) (err "вы не в комнате")
        (not (contains? (:members room) k)) (err (str "вы не в комнате " room-name))
        :else {:reply [:ok (str "вы вышли из комнаты " (:name room))]
               :events [(drop-member world k rk)]})))))

(defn say
  ([world nick text] (say world nick nil text))
  ([{:keys [users rooms history]} nick room-name text]
   (let [at (System/currentTimeMillis)
         text (str/trim (str text))]
     (dosync
      (let [k (->key nick)
            user (get @users k)
            rk (target-room user room-name)
            room (get (ensure rooms) rk)]
        (cond
          (nil? user) not-logged-in
          (str/blank? text) (err "пустое сообщение")
          (nil? rk) (err "вы не в комнате: зайти в комнату <комната>")
          (nil? room) (err (str "нет комнаты " room-name))
          (not (contains? (:members room) k)) (err (str "вы не в комнате " (:name room)))
          :else (do (alter history update rk append-message {:from (:nick user) :text text :at at})
                    {:reply nil
                     :events [(event (:members room) :msg (:name room) (:nick user) text)]})))))))

(defn private-message [{:keys [users]} from to text]
  (let [text (str/trim (str text))]
    (dosync
     (let [fk (->key from)
           tk (->key to)
           sender (get @users fk)
           receiver (get @users tk)]
       (cond
         (nil? sender) not-logged-in
         (str/blank? text) (err "пустое сообщение")
         (nil? receiver) (err (str "пользователь " to " не в сети"))
         :else {:reply nil
                :events [(event [fk tk] :pm (:nick sender) (:nick receiver) text)]})))))

(defn online [{:keys [users]}]
  (apply reply :online (sorted-names (map :nick (vals @users)))))

(defn room-list [{:keys [rooms]}]
  (apply reply :rooms (sorted-names (map :name (vals @rooms)))))

(defn who-in-room
  ([world nick] (who-in-room world nick nil))
  ([{:keys [users rooms]} nick room-name]
   (dosync
    (let [user (get @users (->key nick))
          rk (target-room user room-name)
          room (get @rooms rk)]
      (cond
        (and (nil? room-name) (nil? user)) not-logged-in
        (nil? rk) (err "вы не в комнате")
        (nil? room) (err (str "нет комнаты " room-name))
        :else (apply reply :users (:name room)
                     (sorted-names (keep #(get-in @users [% :nick]) (:members room)))))))))

(defn room-history
  ([world nick] (room-history world nick nil 20))
  ([{:keys [users rooms history]} nick room-name n]
   (dosync
    (let [k (->key nick)
          user (get @users k)
          rk (target-room user room-name)
          room (get @rooms rk)]
      (cond
        (nil? user) not-logged-in
        (nil? rk) (err "вы не в комнате")
        (nil? room) (err (str "нет комнаты " room-name))
        (not (contains? (:members room) k)) (err (str "вы не в комнате " (:name room)))
        :else (reply :hist (:name room) (vec (take-last (max n 0) (get @history rk)))))))))
