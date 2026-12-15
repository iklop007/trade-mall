import { defineStore } from 'pinia'
import api from '../api'

// 购物车全局状态：导航栏角标
export const useCartStore = defineStore('cart', {
  state: () => ({ count: 0 }),
  actions: {
    async refresh() {
      try {
        const list = await api.cartList()
        this.count = list.reduce((sum, item) => sum + item.quantity, 0)
      } catch (e) {
        this.count = 0
      }
    }
  }
})
