(ns messenger.client.core
  (:require [reagent.dom.client :as rdc]
            [messenger.client.store :as store]
            [messenger.client.views :as views]))

(defonce root (delay (rdc/create-root (js/document.getElementById "app"))))

(defn ^:dev/after-load mount []
  (rdc/render @root [views/app]))

(defn init []
  (store/start!)
  (mount))
