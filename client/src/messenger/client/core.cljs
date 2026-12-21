(ns messenger.client.core
  (:require [reagent.dom.client :as rdc]
            [messenger.client.store :as store]))

(defonce root (delay (rdc/create-root (js/document.getElementById "app"))))

(defn app []
  [:div "мессенджер"])

(defn ^:dev/after-load mount []
  (rdc/render @root [app]))

(defn init []
  (store/start!)
  (mount))
