import api from '../lib/axios';
import type { ApiResponse } from '../types/api.types';
import type { GymSpace } from '../types/index';

const path = '/spaces';

export const getSpaces = async (): Promise<GymSpace[]> => {
    const response = await api.get<ApiResponse<GymSpace[]>>(path);
    return response.data.data;
};

export const createSpace = async (name: string): Promise<GymSpace> => {
    const response = await api.post<ApiResponse<GymSpace>>(path, { name });
    return response.data.data;
};

export const updateSpace = async (id: number, name: string): Promise<GymSpace> => {
    const response = await api.put<ApiResponse<GymSpace>>(`${path}/${id}`, { name });
    return response.data.data;
};

export const setSpaceStatus = async (id: number, active: boolean): Promise<GymSpace> => {
    const response = await api.patch<ApiResponse<GymSpace>>(`${path}/${id}/status`, { active });
    return response.data.data;
};
